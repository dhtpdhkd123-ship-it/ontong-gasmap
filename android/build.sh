#!/usr/bin/env bash
# 안드로이드 설치 파일(APK) 만들기. GitHub Actions(.github/workflows/android.yml)에서 실행된다.
# 필요한 것: ANDROID_HOME(안드로이드 SDK), 서명 키(KS_FILE, KS_PASS, KS_ALIAS), APP_VERSION_CODE, APP_VERSION_NAME
set -euo pipefail
cd "$(dirname "$0")"
SDK="${ANDROID_HOME:?ANDROID_HOME 없음}"
BT="$(ls -d "$SDK"/build-tools/* | sort -V | tail -1)"
PLAT="$(ls -d "$SDK"/platforms/android-* | sort -V | tail -1)"
echo "build-tools: $BT / platform: $PLAT"
JAR="$PLAT/android.jar"
rm -rf build && mkdir -p build/gen build/classes build/dex

"$BT/aapt2" compile --dir res -o build/res.zip
"$BT/aapt2" link -o build/base.apk -I "$JAR" --manifest AndroidManifest.xml \
  --java build/gen --min-sdk-version 24 --target-sdk-version 34 \
  --version-code "${APP_VERSION_CODE:-1}" --version-name "${APP_VERSION_NAME:-1.0}" \
  --auto-add-overlay build/res.zip

javac -encoding UTF-8 -source 8 -target 8 -Xlint:-options -bootclasspath "$JAR" -classpath "$JAR" \
  -d build/classes $(find build/gen src -name '*.java')
"$BT/d8" --release --min-api 24 --lib "$JAR" --output build/dex $(find build/classes -name '*.class')

cp build/base.apk build/unsigned.apk
(cd build/dex && zip -qj ../unsigned.apk classes.dex)
"$BT/zipalign" -p -f 4 build/unsigned.apk build/aligned.apk
"$BT/apksigner" sign --ks "$KS_FILE" --ks-pass env:KS_PASS --key-pass env:KS_PASS --ks-key-alias "${KS_ALIAS:-gasmap}" \
  --out build/cashback-gasmap.apk build/aligned.apk
"$BT/apksigner" verify --print-certs build/cashback-gasmap.apk
ls -l build/cashback-gasmap.apk
