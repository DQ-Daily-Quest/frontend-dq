# 앱 ID 변경: com.playdailyquest.app (chore/app-id)

스토어에 올릴 때 `com.dailyquest.app`은 다른 키로 이미 등록돼 있다는 안내가 나왔다(Android Studio의 개발자 인증 확인).
팀에서 앱 ID를 `com.playdailyquest.app`으로 바꾸기로 했다(2026-12-03).

## 바꾼 것

- `app/build.gradle.kts`의 `applicationId`만 `com.playdailyquest.app`으로 바꿨다.
- 코드 패키지(`namespace = "com.dailyquest.app"`)와 폴더는 그대로다. 앱 ID와 코드 패키지는 따로 둘 수 있고, 바꾸면 파일 수백 개를 옮겨야 한다.
- 앱 ID를 직접 쓰는 코드는 없다. 사진 첨부(FileProvider)는 `${applicationId}`·`context.packageName`을 써서 새 ID를 따라간다.

## 그대로인 것

- 출시 키(`dq-release.jks`, 별칭 `dq`), SHA-1 `46:50:02:00:3F:BF:59:1E:C4:B3:85:E5:7F:57:1E:6B:7F:8A:A9:53`, 카카오 키 해시 `RlACAD+/WR7Es4Xlf1cea3+KqVM=`.
- 카카오 앱 키, 구글 서버(웹) 클라이언트 ID(`local.properties`).
- 서버 주소와 서버 설정.

## 다른 곳에 등록해야 하는 것

| 어디 | 할 일 | 상태 |
|---|---|---|
| Firebase(`dq-daily-quest`) | Android 앱 `com.playdailyquest.app` 추가, `google-services.json` 다시 받기 | 완료(두 앱 ID가 모두 든 파일) |
| 구글 로그인(Google Cloud) | Android OAuth 클라이언트 `com.playdailyquest.app` + 출시 키 SHA-1. Play 앱 서명 SHA-1도 나중에 추가 | 백엔드 |
| 카카오 | Android 플랫폼에 패키지명 `com.playdailyquest.app` 추가(키 해시 그대로) | 카카오 앱 관리자 |
| Play Console | 새 앱 ID로 앱 만들기 | 백엔드 |

- `google-services.json`은 Git에 올리지 않는다. 새 파일에는 `com.dailyquest.app`과 `com.playdailyquest.app`이 모두 들어 있어 예전 브랜치도 빌드된다.

## 확인 (2026-12-03)

- 디버그·출시용 APK의 앱 ID가 `com.playdailyquest.app`(aapt2로 확인).
- 빌드에 들어간 Firebase 설정이 `com.playdailyquest.app` 앱의 것.
- 단위 테스트 821개 모두 통과.
- 폰에서는 예전 `com.dailyquest.app`과 다른 앱으로 깔린다. 예전 앱은 지우면 된다.
- 전체 UI 테스트 261개 중 260개 통과. 실패 1개는 `FaceStudioTestScreenTest.savedFacesShowWithoutStartingThe3dStudio`(전부터 전체 실행 때만 실패, "Compose busy"). 따로 돌려 통과.
- 에뮬레이터에 `com.playdailyquest.app`으로 깔고 켜서 Firebase가 정상(`FirebaseApp initialization successful`).
- 구글·카카오 로그인은 두 곳에 새 앱 ID가 등록된 뒤 출시용 APK로 확인한다.
