# Daily Quest - Android Client

![Kotlin](https://img.shields.io/badge/Kotlin-2.2.10-7F52FF?logo=kotlin&logoColor=white)
![Jetpack Compose](https://img.shields.io/badge/Jetpack%20Compose-BOM%202026.02.01-4285F4?logo=jetpackcompose&logoColor=white)
![Material 3](https://img.shields.io/badge/Material%203-Compose-6750A4)
![Retrofit](https://img.shields.io/badge/Retrofit-3.0.0-48B983)
![OkHttp](https://img.shields.io/badge/OkHttp-4.12.0-3E4348)
![Media3](https://img.shields.io/badge/Media3%20ExoPlayer-1.4.1-FF6F00)
![Android](https://img.shields.io/badge/Android-minSdk%2024%20%7C%20targetSdk%2037-3DDC84?logo=android&logoColor=white)

## 1. Project Overview

Daily Quest is a gamified Android service for building daily habits with friends. Users create or join rooms, complete everyday missions, prove them with photos or videos, and earn coins when their proofs are approved. Coins can be spent in a shop on items for a character and a personal space.

This repository contains the Android client. It communicates with the Daily Quest REST backend (see [Related Repository](#12-related-repository)).

## 2. Key Features

The following features are implemented and connected to the real backend API.

**Accounts and security**
- Email sign-up and login
- Google login (Credential Manager) and Kakao login
- JWT authentication with automatic access-token refresh
- Tokens stored encrypted with an Android Keystore key
- Password recovery by emailed 6-digit code (request, verify, reset) for email-registered accounts

**Rooms**
- Public and private room creation, public room search, and joining by invite code
- Room membership and owner-only management (permissions enforced by the server)

**Missions and proofs**
- Daily (app-generated) missions and member-assigned missions
- Photo and video proof submission with upload
- Approval, rejection and resubmission of proofs by room members
- Automatic approval for single-member rooms (applied by the server)
- In-app video playback with thumbnails (Media3 ExoPlayer)
- Mission list filtered by status, with Korean status labels

**Economy**
- Coin rewards for approved missions and streak tracking
- Shop with category filters, item details and purchases
- User inventory
- Coin transaction history
- A single session-backed coin balance shown on the Home, Mission, Shop and My pages

**Social and notifications**
- Room proof feed covering the last 24 hours (newest first, pagination, refresh), with a story-style preview strip built from the same feed data
- Proof reactions (five emojis: ❤️ 🔥 👏 😂 😮; several per proof, add and remove) and deletion of your own pending proofs
- In-app notification inbox with unread filter, per-item and bulk read, and a server-synced unread badge on the Home bell
- FCM push notifications with Android 13+ permission handling; tapping a notification opens the related mission, proof or room using the same routing as the inbox

**Profile and account management**
- Profile page with streak and mission statistics
- Nickname editing
- Password change (menu hidden for social-only accounts, based on the server `hasPassword` flag)
- Account withdrawal with confirmation safeguards (password omitted for social-only accounts)

## 3. Screenshots

Screenshots are captured from a running emulator build.

<!--
Add images under docs/screenshots/ and reference them, for example:
![Home](docs/screenshots/home.png)
-->

| Home | Missions | Proof | Shop | My Page |
|------|----------|-------|------|---------|
| <img src="docs/screenshots/home.png" width="200" /> | <img src="docs/screenshots/missions.png" width="200" /> | _TBD_ | <img src="docs/screenshots/shop.png" width="200" /> | <img src="docs/screenshots/my-page.png" width="200" /> |

## 4. Tech Stack

| Area | Technology | Version |
|------|------------|---------|
| Language | Kotlin | 2.2.10 |
| Build | Android Gradle Plugin / Gradle | 9.3.3 / 9.5.0 |
| UI | Jetpack Compose (BOM), Material 3 | 2026.02.01 |
| Navigation | Navigation Compose | 2.10.2 |
| Lifecycle | Lifecycle ViewModel / Runtime Compose | 2.10.0 |
| Networking | Retrofit, OkHttp | 3.0.0, 4.12.0 |
| Serialization | Kotlin Serialization (JSON) | 1.9.0 |
| Concurrency | Kotlin Coroutines, StateFlow | 1.10.2 |
| Push | Firebase Cloud Messaging (Firebase BoM) | 34.5.0 |
| Secure storage | Android Keystore (AES-256/GCM) | platform |
| Media | Media3 ExoPlayer and UI | 1.4.1 |
| Social login | AndroidX Credentials + Google ID, Kakao SDK (`v2-user`) | 1.6.0, 1.1.1, 2.26.0 |
| Unit tests | JUnit 4, kotlinx-coroutines-test, MockWebServer | 4.13.2, 1.10.2, 4.12.0 |
| UI tests | Compose UI Testing, AndroidX Test (JUnit ext, Espresso) | BOM, 1.3.0, 3.7.0 |

**Android requirements:** `minSdk 24`, `targetSdk 37`, `compileSdk 37`, Java 11 source/target compatibility.

## 5. Architecture

The app follows MVVM with a Repository layer and manual dependency injection. `AppContainer` creates the API client, `SessionManager` and repositories, and ViewModels obtain them through `ViewModelProvider.Factory` classes. `SessionManager` holds the authenticated user and coin balance as a `StateFlow` that screens observe, so the balance is shared across screens.

```mermaid
flowchart LR
    UI["Compose UI<br/>(screens, components)"] -->|user actions| VM["ViewModels<br/>(StateFlow UI state)"]
    VM -->|state| UI
    VM --> Repo["Repositories<br/>(Auth, Room, Mission, Proof,<br/>Shop, Inventory, Profile)"]
    Repo -->|suspend calls| API["DqApi (Retrofit)<br/>+ OkHttp interceptors"]
    API -->|HTTPS / JSON| BE[("Backend REST API")]
    API -. "401: refresh / session expiry" .-> SM["SessionManager<br/>(session + user profile StateFlow)"]
    Repo -->|update profile and coins| SM
    SM -->|session state| UI
    SM --- TS["Encrypted token store<br/>(Android Keystore)"]
    API --- TS
```

- **UI:** Compose screens under `ui/` and navigation in `navigation/`.
- **ViewModels:** hold screen state as `StateFlow` and guard against duplicate submissions.
- **Repositories:** wrap API calls with `apiCall` and return `ApiResult`, mapping server errors to Korean user-facing messages.
- **Authentication:** an OkHttp interceptor adds the bearer token, an authenticator refreshes it, and a session guard ends the session on unrecoverable 401 responses.

The story strip is a preview of the room feed, and the development-only Catalog screens still use sample data; avatar and room decoration are connected to the backend. See [Development Status](#10-development-status).

## 6. Project Structure

```
frontend-dq
├── app/src
│   ├── main/java/com/dailyquest/app
│   │   ├── MainActivity.kt, DQApplication.kt
│   │   ├── navigation/            # Routes, NavGraph
│   │   ├── data
│   │   │   ├── remote/            # DqApi, NetworkModule, ApiConfig, ApiError, dto/
│   │   │   ├── auth/              # AppContainer, SessionManager, AuthRepository,
│   │   │   │                      # token store (Keystore), interceptors, social/ (Google, Kakao)
│   │   │   ├── room/              # RoomRepository, validation, error messages
│   │   │   ├── mission/           # MissionRepository and models
│   │   │   ├── proof/             # ProofRepository, UploadRepository, ProofSync
│   │   │   ├── shop/              # ShopRepository, InventoryRepository
│   │   │   ├── profile/           # ProfileRepository, validation, error messages
│   │   │   └── customization/     # Sample-data store for avatar/decoration UI
│   │   └── ui
│   │       ├── auth/, room/, mission/, proof/, shop/, profile/   # ViewModels (and proof screens)
│   │       ├── screens/           # Compose screens
│   │       ├── components/        # Shared Compose components (including the coin pill)
│   │       └── theme/
│   ├── test/                      # JVM unit tests
│   └── androidTest/               # Compose UI / instrumented tests (fake API)
├── docs/social-login-setup.md     # Google/Kakao local setup notes
├── gradle/libs.versions.toml      # Version catalog
└── build.gradle.kts, settings.gradle.kts
```

## 7. Getting Started

### Prerequisites
- Recent Android Studio with an Android SDK that supports API 37
- JDK 11 or newer (the JDK bundled with Android Studio works)
- An emulator or a physical Android device running Android 7.0 (API 24) or higher

### Clone and open
```bash
git clone https://github.com/DQ-Daily-Quest/frontend-dq.git
cd frontend-dq
```
Open the folder in Android Studio and let Gradle sync.

### Local configuration
Email login works without any extra configuration. Social login keys are injected at build time from `local.properties` (not committed) or environment variables. Without them the build still succeeds and the social buttons report that the build is not configured.

```properties
# local.properties (never commit this file)
dq.googleServerClientId=<your-google-web-oauth-client-id>
dq.kakaoNativeAppKey=<your-kakao-native-app-key>
```

Environment variable alternatives: `DQ_GOOGLE_SERVER_CLIENT_ID`, `DQ_KAKAO_NATIVE_APP_KEY`. Values are provided by the backend team. Rebuild after changing them. The server base URL is defined in `ApiConfig.kt`.

Push notifications need a Firebase `app/google-services.json` for package `com.dailyquest.app`. The file is git-ignored; obtain it from the Firebase project owner. Without it the app still builds and runs, but push is disabled.

For Google and Kakao, your debug signing key must also be registered with the respective console. See [docs/social-login-setup.md](docs/social-login-setup.md) (written in Korean) for details and emulator troubleshooting.

### Build and run
```bash
./gradlew assembleDebug      # build the debug APK
./gradlew installDebug       # install on a connected device or emulator
```
Or select a device in Android Studio and press Run. A device with Google Play services is needed for Google login.

### Run tests
See [Testing](#9-testing).

## 8. API Integration

- **REST client:** `DqApi` is a Retrofit interface using Kotlin Serialization; `NetworkModule` configures OkHttp (timeouts, interceptors); no HTTP body logging is used, and debug error details mask sensitive values.
- **JWT refresh:** requests carry a bearer access token. On `401 TOKEN_EXPIRED`, an OkHttp `Authenticator` refreshes the tokens once (serialized across concurrent requests) and retries the original request. If the refresh token is rejected, the session ends and the user returns to the login screen.
- **Duplicate-request protection:** state-changing requests such as purchases, proof submission, nickname/password changes and withdrawal use the `X-DQ-No-Retry` header, which disables OkHttp's automatic connection retry for that call. ViewModels also block repeated taps while a request is in flight.
- **Lost responses:** when the outcome of a state-changing request is unknown, the app re-queries server state (for example inventory and balance after a purchase) instead of retrying blindly. If a withdrawal result cannot be confirmed, the app reports it as unconfirmed rather than successful.
- **Error handling:** server error codes are parsed into `ApiException` and mapped to Korean messages per feature.

Notifications and push: the FCM token is registered with `PUT /users/me/fcm-token` after login and whenever it changes (idempotent; the server keeps one token per user). Backend v0.8 unlinks the token on logout, password reset and withdrawal and adds `DELETE /users/me/fcm-token`, but the deployed server did not expose that endpoint when last checked, so the app does not call it. Push messages are hidden while logged out and the notification tray is cleared on logout or account change. Inbox items and push payloads (`type`, `roomId`, `missionId`, `proofId`, all strings and optional) share one router, and IDs are parsed as untrusted input.

## 9. Testing

Latest recorded results:

- 597 unit tests passed (includes 429 / account-input rules)
- 164 instrumented tests passed (run with `adb shell am instrument` so app data is kept)
- Debug build successful

Backend rate limit (HTTP 429 `TOO_MANY_REQUESTS`, `Retry-After` seconds) is shown as a Korean message with the wait time and is never retried automatically. Emails are trimmed and lowercased; passwords are 8~64 characters and at most 72 UTF-8 bytes (Korean up to 24); nicknames are trimmed, 2~12 characters, and must not start with "탈퇴회원".

The password-reset flow is verified only against a fake API; it has not been exercised against the real server by automated tests.

```bash
# Unit tests
./gradlew testDebugUnitTest

# Build the instrumented test APK
./gradlew assembleDebugAndroidTest

# Instrumented tests (requires a running emulator or device).
# Note: connectedDebugAndroidTest uninstalls the app afterwards, which erases its data and login session.
./gradlew connectedDebugAndroidTest

# Same tests while keeping app data: install both APKs, then run the instrumentation directly
adb install -r -t app/build/outputs/apk/debug/app-debug.apk
adb install -r -t app/build/outputs/apk/androidTest/debug/app-debug-androidTest.apk
adb shell am instrument -w -r com.dailyquest.app.test/com.dailyquest.app.DQTestRunner

# A single instrumented test class
./gradlew connectedDebugAndroidTest -Pandroid.testInstrumentationRunnerArguments.class=com.dailyquest.app.ProfileFlowTest
```

Unit tests use JUnit, coroutine test utilities and MockWebServer. Instrumented tests use Compose UI testing with a fake API, so they do not send state-changing requests to a real server.

## 10. Development Status

**Completed**
- Authentication (email, Google, Kakao, JWT refresh)
- Room management
- Mission management
- Proof submission and approval
- Coin rewards
- Shop and inventory
- Profile and account management
- Password recovery
- 3D avatar, gender selection and item equipping
- Room decoration and furniture placement
- Room proof feed, reactions and notification inbox
- FCM push notifications

**In progress / planned**
- Avatar profile display and 3D loading performance (handled by a separate team member)
- Rankings (the backend has no ranking API yet)
- Expiring 24-hour stories (the backend has no story API; the current story strip is a preview of the room feed)
- Final integration and physical device testing

## 11. Team

**Team JJJ (Triple J)**

Individual member roles are not listed yet. See the [contributors page](https://github.com/DQ-Daily-Quest/frontend-dq/graphs/contributors) for commit authors.

## 12. Related Repository

- Frontend: https://github.com/DQ-Daily-Quest/frontend-dq
- Backend: https://github.com/DQ-Daily-Quest/backend-dq
