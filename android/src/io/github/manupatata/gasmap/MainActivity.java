package io.github.manupatata.gasmap;

import android.Manifest;
import android.app.Activity;
import android.content.ActivityNotFoundException;
import android.content.Intent;
import android.content.pm.PackageManager;
import android.graphics.Color;
import android.net.Uri;
import android.os.Build;
import android.os.Bundle;
import android.webkit.GeolocationPermissions;
import android.webkit.ValueCallback;
import android.webkit.WebChromeClient;
import android.webkit.WebResourceError;
import android.webkit.WebResourceRequest;
import android.webkit.WebSettings;
import android.webkit.WebView;
import android.webkit.WebViewClient;

/**
 * 온통대전 캐시백 주유소 안드로이드 앱.
 * 사이트(GitHub Pages)를 그대로 띄우는 껍데기라, 사이트를 고치면 앱도 자동으로 최신이 된다.
 * 사이트 밖 링크는 폰 브라우저로, 길찾기(nmap:// tmap:// kakaomap:// geo:)는 그 앱으로 넘긴다.
 */
public class MainActivity extends Activity {
    static final String HOME = "https://manupatata-ship-it.github.io/ontong-gasmap/";
    static final String HOST = "manupatata-ship-it.github.io";
    static final String PATH = "/ontong-gasmap/";
    static final int REQ_LOCATION = 1;

    WebView web;
    GeolocationPermissions.Callback geoCallback;
    String geoOrigin;

    // 뒤로가기: 열린 메뉴·창·주유소 카드가 있으면 그것부터 닫는다
    static final String CLOSE_JS = "(function(){"
        + "var m=document.querySelector('.menu.show');if(m){m.classList.remove('show');return 1}"
        + "var pd=document.getElementById('pageDim');if(pd&&pd.classList.contains('show')){var p=document.getElementById('pageClose');if(p)p.click();else pd.classList.remove('show');return 1}"
        + "var n=document.getElementById('navDim');if(n&&n.classList.contains('show')){n.classList.remove('show');return 1}"
        + "var c=document.getElementById('card');if(c&&c.classList.contains('show')){var x=document.getElementById('cardX');if(x){x.click();return 1}}"
        + "return 0})()";

    @Override
    protected void onCreate(Bundle saved) {
        super.onCreate(saved);
        getWindow().setStatusBarColor(Color.parseColor("#d63a2a"));
        getWindow().setNavigationBarColor(Color.parseColor("#0f1620"));

        web = new WebView(this);
        web.setBackgroundColor(Color.parseColor("#0f1620"));
        setContentView(web);

        WebSettings s = web.getSettings();
        s.setJavaScriptEnabled(true);
        s.setDomStorageEnabled(true);      // 즐겨찾기·설정 저장(localStorage)
        s.setGeolocationEnabled(true);     // 내 위치 찾기
        s.setDatabaseEnabled(true);
        s.setUserAgentString(s.getUserAgentString() + " OntongGasmapApp/1");

        web.setWebViewClient(new WebViewClient() {
            @Override
            public boolean shouldOverrideUrlLoading(WebView view, WebResourceRequest req) {
                return handleUrl(req.getUrl());
            }

            @Override
            public void onReceivedError(WebView view, WebResourceRequest req, WebResourceError err) {
                if (req.isForMainFrame()) showOffline();
            }
        });

        web.setWebChromeClient(new WebChromeClient() {
            @Override
            public void onGeolocationPermissionsShowPrompt(String origin, GeolocationPermissions.Callback cb) {
                if (hasLocationPermission()) {
                    cb.invoke(origin, true, false);
                } else {
                    geoCallback = cb;
                    geoOrigin = origin;
                    requestPermissions(new String[] {
                        Manifest.permission.ACCESS_FINE_LOCATION,
                        Manifest.permission.ACCESS_COARSE_LOCATION }, REQ_LOCATION);
                }
            }
        });

        if (saved != null) web.restoreState(saved);
        else web.loadUrl(HOME);
    }

    boolean hasLocationPermission() {
        return checkSelfPermission(Manifest.permission.ACCESS_FINE_LOCATION) == PackageManager.PERMISSION_GRANTED
            || checkSelfPermission(Manifest.permission.ACCESS_COARSE_LOCATION) == PackageManager.PERMISSION_GRANTED;
    }

    @Override
    public void onRequestPermissionsResult(int code, String[] perms, int[] results) {
        super.onRequestPermissionsResult(code, perms, results);
        if (code == REQ_LOCATION && geoCallback != null) {
            geoCallback.invoke(geoOrigin, hasLocationPermission(), false);
            geoCallback = null;
            geoOrigin = null;
        }
    }

    /** true = 앱 안에서 열지 않음(다른 앱·브라우저로 넘김), false = 앱 안에서 연다 */
    boolean handleUrl(Uri uri) {
        String scheme = uri.getScheme() == null ? "" : uri.getScheme().toLowerCase();
        if ((scheme.equals("https") || scheme.equals("http"))) {
            String path = uri.getPath() == null ? "/" : uri.getPath();
            if (HOST.equalsIgnoreCase(uri.getHost()) && (path + "/").startsWith(PATH)) return false;
            openOutside(new Intent(Intent.ACTION_VIEW, uri));
            return true;
        }
        if (scheme.equals("intent")) {
            try {
                Intent it = Intent.parseUri(uri.toString(), Intent.URI_INTENT_SCHEME);
                it.addCategory(Intent.CATEGORY_BROWSABLE);
                it.setComponent(null);
                it.setSelector(null);
                startActivity(it);
            } catch (Exception e) {
                // 앱이 없으면 페이지가 스스로 웹 길찾기나 안내를 보여 준다
            }
            return true;
        }
        // nmap:// tmap:// kakaomap:// geo: mailto: tel: 같은 앱 연결
        openOutside(new Intent(Intent.ACTION_VIEW, uri));
        return true;
    }

    void openOutside(Intent it) {
        try {
            it.addCategory(Intent.CATEGORY_BROWSABLE);
            startActivity(it);
        } catch (ActivityNotFoundException e) {
            // 설치된 앱이 없음: 페이지의 안내(웹 길찾기 또는 '앱이 없는 것 같아요')에 맡긴다
        } catch (Exception e) {
            // 무시
        }
    }

    void showOffline() {
        String html = "<html><head><meta name='viewport' content='width=device-width,initial-scale=1'></head>"
            + "<body style='margin:0;background:#0f1620;color:#eef2f6;font-family:sans-serif;display:flex;"
            + "flex-direction:column;align-items:center;justify-content:center;height:100vh;text-align:center;padding:24px;box-sizing:border-box'>"
            + "<div style='font-size:20px;font-weight:700;margin-bottom:8px'>인터넷에 연결되지 않았어요</div>"
            + "<div style='color:#9aa7b4;margin-bottom:20px'>지도와 기름 가격을 받아 오려면 인터넷이 필요해요.</div>"
            + "<a href='" + HOME + "' style='background:#d63a2a;color:#fff;text-decoration:none;padding:14px 28px;border-radius:14px;font-weight:700'>다시 시도</a>"
            + "</body></html>";
        web.loadDataWithBaseURL(HOME, html, "text/html", "utf-8", null);
    }

    @Override
    public void onBackPressed() {
        web.evaluateJavascript(CLOSE_JS, new ValueCallback<String>() {
            @Override
            public void onReceiveValue(String v) {
                if ("1".equals(v)) return;
                if (web.canGoBack()) web.goBack();
                else finish();
            }
        });
    }

    @Override
    protected void onPause() {
        super.onPause();
        web.onPause();
    }

    @Override
    protected void onResume() {
        super.onResume();
        web.onResume();
    }

    @Override
    protected void onSaveInstanceState(Bundle out) {
        super.onSaveInstanceState(out);
        web.saveState(out);
    }

    @Override
    protected void onDestroy() {
        if (web != null) web.destroy();
        super.onDestroy();
    }
}
