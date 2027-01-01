<div align="center">

<img alt="Daily Quest 아이콘" src="docs/images/app-icon.png" width="160" />

# Daily Quest — Android

**친구들과 방을 만들고, 매일 미션을 인증하고, 보상으로 내 방과 아바타를 꾸미는 소셜 습관 앱**

Team JJJ

</div>

> [!NOTE]
> 2026년 2학기 모바일 앱 프로젝트로 개발해 Google Play에 출시(2026-12-03, 최종 버전 1.0.3)했고, 학기를 마치며 2026-12-31에 서비스를 종료했습니다.
> 운영 서버와 스토어 페이지는 내려갔으며, 이 저장소는 코드 기록으로 남겨 둡니다.

## 📌 프로젝트 개요

**Daily Quest**는 친구들과 함께 방(Room)에 모여 매일 미션을 수행하고, 사진·영상으로 인증하면 방 멤버가 승인해 주는 습관 형성 앱입니다.
승인된 인증으로 코인과 연속 달성(스트릭) 보너스를 받고, 상점에서 아이템을 사서 3D 아바타와 방을 꾸밀 수 있습니다.

이 레포지토리는 Daily Quest의 **Android 클라이언트(Kotlin + Jetpack Compose)** 입니다.
백엔드 REST API([backend-dq](https://github.com/DQ-Daily-Quest/backend-dq))와 연동해 모든 기능이 실제 서버 데이터로 동작합니다.

## ✨ 주요 기능

| 기능 | 설명 |
|------|------|
| **계정** | 이메일 회원가입·로그인, Google(Credential Manager)·Kakao 로그인, 메일 인증번호로 비밀번호 재설정, 닉네임·비밀번호 변경, 회원 탈퇴 |
| **홈 (마을 지도)** | 내가 속한 방을 마을 지도 위 집으로 표시, 멤버 얼굴 표시, 공개 방 탐색(조회수순), 초대 코드로 참여 |
| **방** | 공개·비공개 방 생성, 멤버 관리, 방장 위임, 방 썸네일 |
| **미션** | 오늘의 미션(앱 제공)과 멤버가 보낸 미션, 특정 멤버 지정 미션, 상태별 필터, 수정·삭제 |
| **인증 제출** | 사진·영상(5초) 인증 업로드, 멤버 승인·거절과 재제출, 영상 재생(Media3 ExoPlayer) |
| **피드·반응** | 최근 24시간 방 인증 피드, 스토리 형식 미리보기, 이모지 반응 5종 |
| **보상·상점** | 승인 시 코인 지급과 스트릭, 카테고리별 상점, 구매, 보유 아이템, 코인 내역 |
| **3D 아바타** | 성별 선택, 머리·눈·피부·상의·하의·신발·모자 착용, SceneView로 GLB 모델 렌더링 |
| **방 꾸미기** | 16×16 3D 방에 가구 배치·회전, 방과 개인 방(My Room) 꾸미기 |
| **알림** | 알림함(안 읽음 필터, 모두 읽음), FCM 푸시(Android 13+ 권한), 알림을 누르면 해당 미션·인증·방으로 이동 |
| **신고·차단** | 인증·사용자·방 신고, 사용자 차단·해제와 차단 목록 |
| **다국어** | 한국어 / English 전환, 서버 메시지와 푸시도 선택한 언어로 수신 |

## 📸 스크린샷

| Home | Missions | Shop | My Page |
|------|----------|------|---------|
| <img src="docs/screenshots/home.png" width="200" /> | <img src="docs/screenshots/missions.png" width="200" /> | <img src="docs/screenshots/shop.png" width="200" /> | <img src="docs/screenshots/my-page.png" width="200" /> |

## 🛠 기술 스택

| 구분 | 기술 |
|------|------|
| 언어 | ![Kotlin](https://img.shields.io/badge/Kotlin-2.2-7F52FF?style=flat-square&logo=kotlin&logoColor=white) ![Coroutines](https://img.shields.io/badge/Coroutines%20·%20StateFlow-1.10-7F52FF?style=flat-square&logo=kotlin&logoColor=white) |
| 플랫폼 | ![Android](https://img.shields.io/badge/Android-minSdk%2024%20·%20targetSdk%2037-3DDC84?style=flat-square&logo=android&logoColor=white) |
| UI | ![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.02-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white) ![Material 3](https://img.shields.io/badge/Material%203-757575?style=flat-square&logo=materialdesign&logoColor=white) ![Navigation](https://img.shields.io/badge/Navigation%20Compose-2.10-4285F4?style=flat-square) |
| 네트워크 | ![Retrofit](https://img.shields.io/badge/Retrofit-3.0-48B983?style=flat-square&logo=square&logoColor=white) ![OkHttp](https://img.shields.io/badge/OkHttp-4.12-3E4348?style=flat-square&logo=square&logoColor=white) ![Kotlin Serialization](https://img.shields.io/badge/Kotlin%20Serialization-1.9-7F52FF?style=flat-square&logo=kotlin&logoColor=white) |
| 3D / 미디어 | ![SceneView](https://img.shields.io/badge/SceneView-4.18%20(GLB)-0E7490?style=flat-square) ![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-1.4-FF6F00?style=flat-square) |
| 인증 | ![Google](https://img.shields.io/badge/Credential%20Manager-Google-4285F4?style=flat-square&logo=google&logoColor=white) ![Kakao](https://img.shields.io/badge/Kakao%20SDK-2.26-FFCD00?style=flat-square&logo=kakaotalk&logoColor=black) ![Keystore](https://img.shields.io/badge/Android%20Keystore-AES--256%2FGCM-3DDC84?style=flat-square&logo=android&logoColor=white) |
| 푸시 | ![Firebase](https://img.shields.io/badge/Firebase%20Cloud%20Messaging-FFCA28?style=flat-square&logo=firebase&logoColor=black) |
| 테스트 | ![JUnit](https://img.shields.io/badge/JUnit%204-25A162?style=flat-square&logo=junit5&logoColor=white) ![MockWebServer](https://img.shields.io/badge/MockWebServer-3E4348?style=flat-square&logo=square&logoColor=white) ![Compose UI Test](https://img.shields.io/badge/Compose%20UI%20Test-4285F4?style=flat-square&logo=jetpackcompose&logoColor=white) |
| 빌드 | ![Gradle](https://img.shields.io/badge/Gradle-9.5%20·%20AGP%209.3-02303A?style=flat-square&logo=gradle&logoColor=white) ![Android Studio](https://img.shields.io/badge/Android%20Studio-3DDC84?style=flat-square&logo=androidstudio&logoColor=white) |

## 🏗 앱 아키텍처

<img width="1200" alt="앱 아키텍처" src="docs/images/architecture.png" />

- **MVVM + Repository** 구조이며, `AppContainer`가 API 클라이언트·`SessionManager`·Repository를 만들어 주는 수동 의존성 주입을 씁니다.
- ViewModel은 화면 상태를 `StateFlow`로 들고 있고, 요청 중에는 버튼 연타를 막습니다.
- `SessionManager`가 로그인 사용자와 코인 잔액을 `StateFlow`로 공유해서 홈·미션·상점·마이 화면의 코인이 항상 같게 보입니다.
- 토큰은 Android Keystore 키로 암호화해 저장합니다.

## 📁 프로젝트 구조

```
com.dailyquest.app
├── MainActivity.kt, DQApplication.kt
├── navigation/                     # Routes, NavGraph
├── data/                           # 데이터 계층 (기능별 Repository)
│   ├── remote/                     # DqApi(Retrofit), NetworkModule, ApiConfig, dto/
│   ├── auth/                       # AppContainer, SessionManager, 토큰 저장소, 인터셉터, social/(Google·Kakao)
│   ├── room/ · mission/ · proof/   # 방, 미션, 인증 제출·업로드
│   ├── shop/ · profile/            # 상점·보유 아이템, 프로필
│   ├── avatar/ · decor/ · assets/  # 3D 아바타, 방 꾸미기, 앱에 포함된 에셋
│   ├── notification/ · push/       # 알림함, FCM
│   ├── safety/                     # 신고·차단
│   └── settings/                   # 언어 설정 (AppLocaleManager)
└── ui/                             # Compose 화면과 ViewModel
    ├── screens/                    # 주요 화면 (홈, 미션, 상점, 계정 …)
    ├── village/                    # 홈 마을 지도
    ├── avatar/ · decor/            # 3D 아바타, 3D 방 편집
    ├── feed/ · proof/              # 피드, 인증 상세
    ├── notification/ · safety/     # 알림함, 신고·차단
    ├── components/ · common/       # 공용 컴포넌트
    ├── i18n/                       # 도메인 용어 한/영 표시
    └── theme/
```

개발 중 작성한 설계·작업 노트는 [docs/](docs/)에 있습니다.

## 🔌 API 연동

| 항목 | 방식 |
|---|---|
| REST 클라이언트 | Retrofit 인터페이스 `DqApi` + Kotlin Serialization, 서버 주소는 `ApiConfig.kt` |
| JWT 재발급 | 요청마다 Bearer 토큰을 붙이고, `401 TOKEN_EXPIRED`이면 OkHttp `Authenticator`가 한 번만 재발급 후 재시도. 재발급도 실패하면 세션을 끝내고 로그인 화면으로 이동 |
| 중복 요청 방지 | 구매·인증 제출·탈퇴처럼 상태를 바꾸는 요청은 `X-DQ-No-Retry` 헤더로 자동 재시도를 끄고, 결과를 모르면 서버 상태를 다시 조회 |
| 오류 처리 | 서버 오류 코드를 `ApiException`으로 바꿔 기능별 안내 문구로 표시. 요청 횟수 제한(429)은 대기 시간을 안내하고 자동 재시도하지 않음 |
| 푸시 | 로그인 후 FCM 토큰을 `PUT /users/me/fcm-token`으로 등록. 알림함과 푸시가 같은 이동 규칙을 씀 |

## 🚀 로컬 실행

**준비물:** Android Studio(API 37 SDK), JDK 11 이상, Android 7.0(API 24) 이상 기기 또는 에뮬레이터

```bash
git clone https://github.com/DQ-Daily-Quest/frontend-dq.git
cd frontend-dq
./gradlew installDebug      # 연결된 기기·에뮬레이터에 디버그 빌드 설치
```

소셜 로그인 키는 `local.properties`(커밋 금지) 또는 환경변수로 넣습니다. 없어도 빌드되며, 이메일 로그인은 그대로 동작합니다.

```properties
dq.googleServerClientId=<Google 웹 OAuth 클라이언트 ID>
dq.kakaoNativeAppKey=<Kakao 네이티브 앱 키>
```

| 설정 | 없을 때 |
|---|---|
| `dq.googleServerClientId` / `DQ_GOOGLE_SERVER_CLIENT_ID` | Google 로그인 버튼이 설정 안내를 표시 |
| `dq.kakaoNativeAppKey` / `DQ_KAKAO_NATIVE_APP_KEY` | Kakao 로그인 버튼이 설정 안내를 표시 |
| `app/google-services.json` (git 제외) | 푸시 알림만 꺼지고 나머지는 동작 |

Google·Kakao 콘솔에 디버그 서명 키를 등록하는 방법은 [docs/social-login-setup.md](docs/social-login-setup.md)에 있습니다.

## 🧪 테스트

```bash
./gradlew testDebugUnitTest            # 단위 테스트
./gradlew connectedDebugAndroidTest    # UI·계측 테스트 (에뮬레이터 필요)
```

- 단위 테스트 817개(`@Test` 기준): JUnit, 코루틴 테스트, MockWebServer로 Repository·ViewModel·입력 검증을 검사합니다.
- UI·계측 테스트 265개: Compose UI 테스트와 가짜 API를 써서 실제 서버에 요청을 보내지 않습니다.
- `connectedDebugAndroidTest`는 끝나면 앱을 지워 로그인 정보도 사라집니다. 데이터를 유지하려면 두 APK를 설치한 뒤 `adb shell am instrument`로 실행합니다.

## 🌿 브랜치 전략

GitHub Flow를 따릅니다. `main`은 항상 빌드 가능한 상태를 유지하며, 작업 단위로 브랜치를 만들어 PR로 병합합니다.

| 브랜치 | 용도 |
|---|---|
| `main` | 출시 가능한 안정 버전 |
| `feat/*` | 새로운 기능 개발 |
| `fix/*` | 버그 수정 |
| `test/*` | 테스트 추가·보강 |
| `docs/*` | 문서 |
| `chore/*` | 설정, 빌드 |
| `release/*` | 출시 준비 (버전 올림, 서명 설정) |

## 📝 커밋 컨벤션

`타입: 작업 내용`

| 타입 | 설명 |
|---|---|
| `feat` | 새로운 기능 추가 |
| `fix` | 버그 수정 |
| `test` | 테스트 코드 작성 |
| `docs` | 문서 작성 및 수정 |
| `design` | 화면·UI 디자인 변경 |
| `perf` | 성능 개선 |
| `style` | 동작 변화 없는 코드 정리 |
| `chore` | 프로젝트 설정, 빌드 |

## 🔗 관련 저장소

- Backend: https://github.com/DQ-Daily-Quest/backend-dq
- Android: https://github.com/DQ-Daily-Quest/frontend-dq
