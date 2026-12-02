# 한국어·영어 지원 뒤 실패하던 단위 테스트 (fix/localized-message-tests)

main(`e123245`)에서 단위 테스트 809개 중 16개가 실패했다(2026-12-02).

## 원인

- **15개**: 한국어·영어 지원에서 뷰모델이 문구 대신 코드값(`__decor_msg_saved__` 등)을 넘기고 화면이 문구로 바꾸게 됐는데, 테스트는 예전 한국어 문구를 기대했다.
- **1개** (`SplashSloganTest`): 글은 같고 줄바꿈만 달랐다. Windows에서 `strings.xml`이 CRLF로 풀려 실패했다.

## 앱 버그 1개

코드값을 화면에서 문구로 바꾸는지 모두 확인했고, 한 곳이 빠져 있었다.

- 인증 상세에서 승인·거절하면 알림에 `__proof_notice_rejected__` 같은 **코드값이 그대로** 떴다(`ProofDetailScreen`).
- 화면 글자에 쓰던 `localizeProofDetailMessage`를 알림에도 쓰게 고쳤다.

## 테스트

- 뷰모델 테스트는 코드값을 확인하고, 사용자에게 보이는 한국어 문구는 새 도우미 `KoStrings`로 `strings.xml`에서 확인한다. 문구 검사를 없애지 않았다.
- `ProofFlowTest`: 승인한 뒤 알림에 문구가 뜨는지 확인을 더했다. 고치기 전 코드로는 실패하고 고친 뒤에는 통과한다.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 809개 모두 통과.
- UI 테스트 `ProofFlowTest` 4개 통과.

## 전체 UI 테스트에서 나온 것

전체 UI 테스트 253개 중 7개가 실패했다. 계속 실패하는 5개는 이 브랜치의 앱 수정을 빼도 똑같이 실패했다.

| 테스트 | 원인 | 고친 것 |
|---|---|---|
| `BlockedUsersTest` 4개 | 영어 에뮬레이터에서 앱이 영어로 떠 "마이" 탭이 "My" | 다른 테스트처럼 한국어로 시작 |
| `SocialFeedUiTest.ownPendingProofCanBeDeletedAfterConfirmation` | **앱 버그**: 내 인증을 지우면 화면이 두 번 뒤로 가고 실패 알림이 뜸 | `ProofDetailViewModel` |
| `MissionFlowTest.missionTabListsServerMissionsBySectionAndOpensDetail` | **앱 버그**: 미션 카드가 글자 너비만 눌림 | `MissionParts` (아래) |
| `FaceStudioTestScreenTest` 1개 | 다시 돌리면 통과(전부터 가끔 실패) | 없음 |

- 삭제 버그: 삭제에 성공하면 목록을 다시 받으라는 신호가 가는데, 인증 상세도 그 신호로 지운 인증을 다시 받아 404가 왔다. 404 처리(`f127f0d`)가 한 번 더 뒤로 보냈다. 미션 상세처럼 이미 삭제했으면 신호를 무시한다.
- 새 단위 테스트 `deletedProofIsNotReloadedByItsOwnChangeSignal`: 고치기 전 코드로는 실패한다. `SocialFeedUiTest`는 바꾸지 않았다.
- 고친 뒤 단위 테스트 810개 모두 통과. `BlockedUsersTest`·`SocialFeedUiTest`·`ProofFlowTest`·`SocialNotificationUiTest`·`ProofRoomSafetyTest` 32개 모두 통과.

## 미션 카드 오른쪽이 눌리지 않던 버그 (2026-12-03)

- `MissionCard`의 누르는 영역이 카드 전체가 아니라 글자 너비였다. 한국어·영어 지원 전부터 있었다(예전 테스트는 글자를 직접 눌러 드러나지 않았다).
- 테스트는 카드 가운데를 누른다. 글이 긴 영어에서는 열리고, 짧은 한국어에서는 열리지 않는다. 전체로 돌리면 바로 앞의 `LanguageSettingsUiTest`가 앱을 한국어로 바꿔 놓아 실패했고, 따로 돌리면 영어 에뮬레이터라 통과했다.
- 카드 전체가 눌리게 고쳤다(`fillMaxWidth`).
- 새 UI 테스트 `wholeMissionCardIsTappable`: 카드 오른쪽 끝을 누른다. 고치기 전 코드로는 실패한다.
- 실패하던 순서(`LanguageSettingsUiTest` 다음)로 미션 관련 UI 테스트 29개 모두 통과. 단위 테스트 810개 모두 통과.
- 전체 UI 테스트(브랜치 마지막): 254개 중 252개 통과. 실패 2개는 `Avatar3dTestScreenTest.clearingCacheDownloadsAgain`(아바타 파일 내려받기 실패)과 `FaceStudioTestScreenTest.savedFacesShowWithoutStartingThe3dStudio`("Compose busy")이다. 이 두 묶음만 두 번 다시 돌리면 10개 모두 통과한다.
