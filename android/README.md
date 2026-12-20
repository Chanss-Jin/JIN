# 매일 출석체크 — Android WebView APK

`https://chanss-jin.github.io/JIN/` 보드를 그대로 감싸는 네이티브 Android 앱입니다.

- `applicationId`: `com.chanssjin.apptechstamp`
- `minSdk 26` / `targetSdk 35` / `compileSdk 35`, Kotlin + Android 프레임워크 API만 사용 (서드파티 의존성 없음)
- 웹뷰: `index.html`이 `window.AndroidBridge.syncStepsStatus(today, done, alarmTime)`를 호출하면
  `SharedPreferences`에 `steps_done_<YYYY-MM-DD>`(Boolean)와 `alarm_time`(`HH:mm`, 기본 `22:00`)을 저장하고
  밤 알림을 예약합니다. 알림 시각이 됐을 때 오늘 걸음수 리워드가 아직 완료 전이면
  `steps_reminder` 채널로 알림을 띄우고 다음 날 알림을 다시 예약합니다.
- 링크 처리: `https://chanss-jin.github.io/JIN`은 웹뷰 안에서, `intent://`는 `Intent.parseUri` 후
  `browser_fallback_url` → Play 스토어 순으로, 그 외 http(s)·커스텀 스킴(`monimoapp://` 등)은
  외부 앱/브라우저로 넘깁니다.

## 빌드

GitHub Actions에 `.github/workflows/android-apk.yml`을 추가한 뒤 Actions 탭에서 실행하거나,
`android/` 변경을 푸시하면 `assembleDebug`가 돌고 `maeil-chulcheck-apk` 아티팩트로
`app-debug.apk`가 올라옵니다.

로컬에서 Android Studio로 열 경우 Gradle **8.10.2**, JDK 17이 필요합니다.
