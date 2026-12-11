// 오피넷 '반경 내 주유소' API로 대전 주유소의 휘발유·경유 가격을 받아 prices.json에 저장한다.
// GitHub Actions에서 실행되며, 인증키는 저장소 비밀값 OPINET_KEY에서 읽는다(파일에 남기지 않음).
import fs from 'node:fs';
import proj4 from 'proj4';

const KEY = process.env.OPINET_KEY;
const MOCK = process.env.OPINET_MOCK; // 시험용: 가짜 응답 파일
if (!KEY && !MOCK) { console.error('OPINET_KEY 비밀값이 없어요'); process.exit(1); }

const KATEC = '+proj=tmerc +lat_0=38 +lon_0=128 +k=0.9999 +x_0=400000 +y_0=600000 +ellps=bessel +units=m +no_defs +towgs84=-115.80,474.99,674.11,1.16,-2.31,-1.63,6.43';
const toK = (lat, lng) => proj4('WGS84', KATEC, [lng, lat]);
const PRODUCTS = ['B027', 'D047']; // 휘발유, 경유

// index.html 안의 주유소 데이터(앱과 같은 id 계산)
const html = fs.readFileSync('index.html', 'utf8');
const m = html.match(/<script id="station-data" type="application\/json">\s*([\s\S]*?)\s*<\/script>/);
const ds = JSON.parse(m[1]);
const norm = s => String(s || '').replace(/\s+/g, ' ').trim();
const addrKey = a => norm(a).replace(/\s*\(.*\)$/, '').split(',')[0].trim();
const hashId = s => { let h = 2166136261; for (const c of s) { h ^= c.codePointAt(0); h = Math.imul(h, 16777619); } return 's' + (h >>> 0).toString(36); };
const ours = ds.stations.map(s => ({ id: hashId(addrKey(s.addr)), names: s.names, lat: s.lat, lng: s.lng, apx: !!s.apx }))
  .filter(s => s.lat && s.lng).map(s => { const [x, y] = toK(s.lat, s.lng); return { ...s, x, y }; });

// 대전을 덮는 격자(반경 5km 원, 간격 6.5km). 주유소가 근처에 없는 점은 건너뛴다.
const xs = ours.map(s => s.x), ys = ours.map(s => s.y);
const STEP = 6500, R = 5000, points = [];
for (let x = Math.min(...xs); x <= Math.max(...xs) + STEP / 2; x += STEP)
  for (let y = Math.min(...ys); y <= Math.max(...ys) + STEP / 2; y += STEP)
    if (ours.some(s => Math.hypot(s.x - x, s.y - y) < R + 300)) points.push([Math.round(x), Math.round(y)]);

const sleep = ms => new Promise(r => setTimeout(r, ms));
async function around(x, y, prodcd) {
  if (MOCK) return JSON.parse(fs.readFileSync(MOCK, 'utf8'))[prodcd].filter(o => Math.hypot(o.GIS_X_COOR - x, o.GIS_Y_COOR - y) <= R);
  const url = `https://www.opinet.co.kr/api/aroundAll.do?out=json&x=${x}&y=${y}&radius=${R}&sort=2&prodcd=${prodcd}&certkey=${encodeURIComponent(KEY)}`;
  for (let i = 0; i < 3; i++) {
    try {
      const r = await fetch(url);
      if (!r.ok) throw new Error('HTTP ' + r.status);
      const j = await r.json();
      return (j.RESULT && j.RESULT.OIL) || [];
    } catch (e) { if (i === 2) throw e; await sleep(2000); }
  }
}

// 오피넷 주유소 모으기
const op = new Map(); // UNI_ID -> {name, x, y, B027, D047}
let calls = 0;
for (const prodcd of PRODUCTS) for (const [x, y] of points) {
  const list = await around(x, y, prodcd); calls++;
  for (const o of list) {
    const id = o.UNI_ID; if (!id) continue;
    const e = op.get(id) || { name: o.OS_NM, x: +o.GIS_X_COOR, y: +o.GIS_Y_COOR };
    const p = Math.round(+o.PRICE); if (p > 0) e[prodcd] = p;
    op.set(id, e);
  }
  if (!MOCK) await sleep(300);
}
if (!op.size) { console.error('오피넷에서 받은 주유소가 없어요. 인증키나 API 상태를 확인하세요'); process.exit(1); }

// 짝 맞추기: 가까운 곳 중 이름이 겹치면 우선, 아니면 아주 가까운 곳(대략 위치는 넓게)
const clean = s => norm(s).replace(/\(주\)|㈜|주식회사|\(유\)|유한회사|주유소|셀프|직영|에너지|SK|GS|S-OIL|에쓰오일|현대오일뱅크|오일뱅크|칼텍스|지에스|에스케이|알뜰|농협|NH|[()\s\-·.]/gi, '');
const bigrams = s => { const t = clean(s); const b = new Set(); for (let i = 0; i < t.length - 1; i++) b.add(t.slice(i, i + 2)); if (t.length === 1) b.add(t); return b; };
const sim = (a, b) => { const A = bigrams(a), B = bigrams(b); if (!A.size || !B.size) return 0; let n = 0; for (const g of A) if (B.has(g)) n++; return n / Math.min(A.size, B.size); };
const opList = [...op.entries()].map(([uni, e]) => ({ uni, ...e }));
const pairs = [];
for (const s of ours) for (const o of opList) {
  const d = Math.hypot(s.x - o.x, s.y - o.y);
  if (d > (s.apx ? 2500 : 1500)) continue;
  const n = Math.max(...s.names.map(nm => sim(nm, o.name)));
  let score = -1;
  if (n >= 0.5) score = 100 + n * 10 - d / 100;        // 이름이 맞음
  else if (d <= 120) score = 50 - d / 10;               // 이름은 다르지만 거의 같은 자리
  if (score > 0) pairs.push({ s, o, score, d, n });
}
pairs.sort((a, b) => b.score - a.score);
const usedS = new Set(), usedO = new Set(), out = {};
for (const p of pairs) {
  if (usedS.has(p.s.id) || usedO.has(p.o.uni)) continue;
  usedS.add(p.s.id); usedO.add(p.o.uni);
  const r = { uni: p.o.uni, nm: p.o.name };
  if (p.o.B027) r.g = p.o.B027;
  if (p.o.D047) r.d = p.o.D047;
  out[p.s.id] = r;
}

const now = new Date(Date.now() + 9 * 3600e3).toISOString().slice(0, 16).replace('T', ' '); // 한국 시간
const result = { updatedAt: now, source: '오피넷(한국석유공사)', matched: Object.keys(out).length, total: ds.stations.length, prices: out };
fs.writeFileSync('prices.json', JSON.stringify(result));
console.log(`호출 ${calls}번 · 오피넷 주유소 ${op.size}곳 · 짝 맞춤 ${result.matched}/${result.total}곳 · ${now}`);
