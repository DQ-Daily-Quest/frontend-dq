# 사용자 신고·차단 (feat/user-report-block)

다른 사람 방("OO님의 방") 아래에 "신고하기"·"차단하기" 버튼을 둔다.
백엔드 API가 아직 없어서 1단계는 화면과 확인 창까지 만들고, 서버 연결 자리는 비워 둔다. API가 생기면 2단계에서 연결한다.

## S-1. 버튼과 창 (2026-12-01)

### 화면

- [UserRoomScreen.kt](../app/src/main/java/com/dailyquest/app/ui/decor/UserRoomScreen.kt): 방 아래 "방을 누르면 크게 볼 수 있어요." 밑에 테두리 버튼 둘("신고하기" `userReport`, "차단하기" `userBlock`).
  - 내 방이면(로그인한 내 userId와 같으면) 두지 않는다.
- **신고 창**(`userReportDialog`): 빨간 ✕ 아이콘, "OO님을 신고할까요?", "신고 사유를 골라 주세요.", 사유 4개 중 하나를 고른다.
  - 사유: 부적절한 방 꾸미기·사진(`INAPPROPRIATE`), 욕설·괴롭힘(`ABUSE`), 스팸·광고(`SPAM`), 기타(`OTHER`)
  - 사유를 고르기 전에는 "신고하기"를 누를 수 없다. 창을 다시 열면 사유는 비어 있다.
  - 신고가 되면 초록 알림 "신고했어요. 확인한 뒤 조치할게요." 그 사람 방에 그대로 있다.
- **차단 창**: 앱 확인 창(`DqConfirmDialog`), 빨간 ✕ 아이콘, "OO님을 차단할까요?", 취소 · 차단하기.
  - 차단이 되면 초록 알림 "OO님을 차단했어요."를 띄우고 이전 화면으로 돌아간다.
  - 차단하면 무엇이 안 보이게 되는지는 백엔드가 정하면 설명 글을 넣는다(지금은 제목만).
- 실패(네트워크·서버 오류)하면 창을 그대로 두고 빨간 알림. 보내는 중에는 확인 버튼을 막는다.

### 서버 연결 자리

- [UserSafety.kt](../app/src/main/java/com/dailyquest/app/data/safety/UserSafety.kt): `UserSafety`(신고 `report(userId, reason)`, 차단 `block(userId)`)와 `ReportReason`.
- 지금 앱은 `NotReadyUserSafety`(`ready = false`)를 쓴다. 버튼과 창은 그대로 열리지만 서버로 보내지 않고, 확인을 누르면 창을 닫고 빨간 알림 "신고(차단) 기능을 준비하고 있어요. 곧 사용할 수 있어요."를 띄운다.
- `AppContainer.userSafety`로 넣는다. UI 테스트는 보낸 요청을 기록하는 가짜(`TestSafetyCalls`)를 넣는다.
- 화면 상태는 [UserSafetyViewModel.kt](../app/src/main/java/com/dailyquest/app/ui/decor/UserSafetyViewModel.kt).

### 2단계(API 연결)에서 할 일

1. 백엔드 API 모양에 맞춰 `DqApi`에 신고·차단 호출을 더한다.
2. `UserSafety`를 구현한 저장소를 만들고 `AppContainer.userSafety` 기본값을 바꾼다(`ready = true`).
3. `ReportReason.code`를 서버 값에 맞춘다. 사유 목록이 다르면 바꾼다.
4. 차단 설명 글, 차단한 사람 목록·차단 풀기(필요하면 마이페이지), 차단한 사람이 방·피드에서 어떻게 보일지.

### 테스트

- 새 단위 테스트 `UserSafetyViewModelTest` (6개): 준비 전에는 보내지 않음, 사유 없으면 안 보냄, 신고 성공, 창을 다시 열면 사유 비움, 차단 성공 후 나가기, 실패하면 창 유지·빨간 알림.
- 새 UI 테스트 `UserRoomSafetyTest` (4개): 사유를 골라야 신고됨(보낸 값 `report:8:SPAM`), 차단은 묻고 나서 방을 나감(취소하면 안 보냄), 서버 연결 전에는 "준비 중"만, 내 방에는 버튼 없음.
- `MemberStoryRingTest` 5개(멤버 얼굴 → 방) 그대로 통과.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 790개 모두 통과.
- 에뮬레이터 화면 확인: 방 아래 두 버튼, 사유를 고른 신고 창, 차단 확인 창.
