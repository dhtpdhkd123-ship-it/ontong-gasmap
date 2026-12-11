# 안드로이드 앱 (APK)

사이트(https://manupatata-ship-it.github.io/ontong-gasmap/)를 그대로 띄우는 안드로이드 앱이에요.
사이트를 고치면 앱도 자동으로 최신 화면이 되니, APK를 다시 보낼 일은 거의 없어요.

- 공개 다운로드 링크: https://github.com/manupatata-ship-it/ontong-gasmap/releases/download/android/cashback-gasmap.apk (빌드할 때마다 같은 주소의 파일이 바뀌어요)
- 만들기: `android/` 파일을 바꿔 main에 올리거나 GitHub Actions의 '안드로이드 앱 만들기'를 직접 실행하면 APK가 만들어져요.
- 서명 키는 저장소에 넣지 않아요. 저장소 Secrets에 ANDROID_KEYSTORE_BASE64, ANDROID_KEYSTORE_PASSWORD가 있으면 그 키로,
  없으면 빌드마다 새 키로 서명해요. 새 키로 만든 APK는 이미 설치한 앱 위에 덮어 설치되지 않으니(지우고 다시 설치),
  계속 업데이트하려면 고정 키를 Secrets에 넣어 주세요.
- 앱 안: 위치 권한 요청, 길찾기 앱(네이버지도·티맵·카카오맵) 연결, 사이트 밖 링크는 폰 브라우저로, 뒤로가기는 열린 창부터 닫기.
