# 1.0.1: 구글 로그인 고침 (release/1.0.1)

스토어에 올린 1.0에서 이메일·카카오 로그인은 되는데 구글 로그인만 실패했다("Google login failed", 로그 `[28444] Developer console is not set up correctly`).

## 원인

- 구글 로그인 요청에 넣는 `serverClientId`(`BuildConfig.GOOGLE_SERVER_CLIENT_ID`)에 **Android 유형 클라이언트 번호**(`80867253883-knou…`, Google Cloud의 "DQ Android (frontend1 debug)")가 들어가 있었다.
- 여기에는 **웹 애플리케이션 유형 클라이언트 번호**("DQ server", `80867253883-vj1s…`)를 넣어야 한다. 서버도 이 번호로 발급된 토큰만 받는다.
- 이 값은 코드가 아니라 빌드하는 PC의 `local.properties`(`dq.googleServerClientId`) 또는 환경변수 `DQ_GOOGLE_SERVER_CLIENT_ID`에서 읽는다. Git에는 없다.

## 바꾼 것

- 이 PC의 `local.properties`: `dq.googleServerClientId`를 "DQ server" 번호로 바꿨다(커밋하지 않음). **AAB는 이 값이 든 PC에서 빌드해야 한다.**
- `app/build.gradle.kts`: `versionCode` 1 → 2, `versionName` "1.0" → "1.0.1". Play는 같은 `versionCode`를 다시 받지 않는다.

## 확인 (2026-12-04)

- 디버그·출시용 빌드의 `BuildConfig`: `GOOGLE_SERVER_CLIENT_ID = 80867253883-vj1s…`, `VERSION_CODE = 2`, `VERSION_NAME = "1.0.1"`, `APPLICATION_ID = com.playdailyquest.app`.
- 출시용 APK(aapt2): `com.playdailyquest.app`, versionCode 2, versionName 1.0.1.
- 단위 테스트 821개 모두 통과.
- 실제 구글 계정 로그인은 스토어(또는 서명한 출시용 APK)에서 확인한다.

## 다음

- 같은 업로드 키(`dq-release.jks`, SHA-1 `46:50:02:…:A9:53`)로 release AAB를 만들어 백엔드에 보낸다.
- 보내기 전에 AAB 안의 구글 번호·버전·앱 ID·서명을 확인한다.
- (선택, 다음에) 앱이 영어일 때 약관·개인정보·계정 삭제 링크를 영어판(`https://playdailyquest.com/en/…`)으로 열기.
