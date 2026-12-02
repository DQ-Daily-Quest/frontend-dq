# 사용자 신고·차단 (feat/user-report-block)

스토어 등록에 필요한 "앱 안 신고·차단"(백엔드 API v0.21, `../backend-dq/docs/api.md` 13장).
백엔드 요청 중 이 브랜치는 **신고·차단만** 한다(가입 약관·탈퇴 문구·release 빌드는 다른 작업).

| 단계 | 내용 | 상태 |
|---|---|---|
| S-1 | 다른 사람 방 아래 "신고하기"·"차단하기" 버튼과 창(API 전) | 완료 |
| S-2 | 사람 신고·차단을 서버에 연결, 사유 8개, 차단 버튼 빨간색 | 완료 |
| S-3 | 인증 신고·올린 사람 차단(인증 상세·피드, 목록 새로 받기), 방 신고(방 화면 ⋮ 메뉴) | 완료 |
| S-4 | 마이 화면 "차단 관리"(목록·차단 풀기) | 완료 |
| S-5 | 미션 보내기 `CANNOT_SEND_MISSION` 문구, 실서버 확인, 전체 UI 테스트 | 완료 |

### API (v0.21, 13장)

- 신고 `POST /reports` `{ targetType, targetId, reason, detail? }` → 201. `targetType`: `PROOF`·`USER`·`ROOM`·`MISSION`. 같은 대상을 다시 신고해도 한 건(201).
- 사유 `reason`: `SPAM`(스팸·광고) · `SEXUAL`(음란물) · `VIOLENCE`(폭력) · `HARASSMENT`(괴롭힘) · `HATE`(혐오) · `ILLEGAL`(불법) · `PRIVACY`(개인정보·초상권 침해) · `OTHER`(기타). `detail`은 선택, 500자.
- 오류: 내 것 신고 `409 CANNOT_REPORT_SELF`, 볼 수 없는 대상 `403 FORBIDDEN`, 없는 대상 `404 *_NOT_FOUND`.
- 신고한 **인증**은 신고한 사람의 피드·승인 대기에서 바로 빠진다(목록을 다시 받아야 함). 처리 결과는 앱에 알리지 않는다.
- 차단 `PUT`·`DELETE /users/me/blocks/{userId}` → 204, 목록 `GET /users/me/blocks`. 나를 차단 `409 CANNOT_BLOCK_SELF`.
- 차단하면 상대 인증이 내 피드·승인 대기·`pendingProofCount`에서 빠지고, 상대의 인증 제출·미션 생성 알림이 오지 않는다. 멤버 목록·프로필·미션 목록·방 꾸미기에는 그대로 보인다. 상대에게 알리지 않는다.
- 나를 차단한 멤버를 지정해 미션을 보내면 `403 CANNOT_SEND_MISSION` "이 멤버에게는 미션을 보낼 수 없습니다."

## S-1. 버튼과 창 (2026-12-01)

API가 나오기 전에 만든 화면. S-2에서 바뀐 것: 사유·문구·태그(아래 S-2 참고), "준비 중" 동작은 없앰.

- [UserRoomScreen.kt](../app/src/main/java/com/dailyquest/app/ui/decor/UserRoomScreen.kt): 방 아래 "방을 누르면 크게 볼 수 있어요." 밑에 버튼 둘("신고하기" `userReport`, "차단하기" `userBlock`). 내 방이면(로그인한 내 userId와 같으면) 두지 않는다.
- 신고 창: 사유를 골라야 "신고하기"를 누를 수 있다. 창을 다시 열면 사유는 비어 있다. 신고만 하면 그 사람 방에 그대로 있다.
- 차단 창: 앱 확인 창(`DqConfirmDialog`), 빨간 ✕ 아이콘, "OO님을 차단할까요?", 취소 · 차단하기(`userBlockConfirm`·`userBlockCancel`). 차단이 되면 초록 알림 "OO님을 차단했어요."를 띄우고 이전 화면으로 돌아간다.
- 실패(네트워크·서버 오류)하면 창을 그대로 두고 빨간 알림. 보내는 중에는 확인 버튼을 막는다.
- 화면 상태는 [UserSafetyViewModel.kt](../app/src/main/java/com/dailyquest/app/ui/decor/UserSafetyViewModel.kt).

## S-2. 서버 연결과 사유 8개 (2026-12-02)

main(#30 홈 지도 분홍 테두리)을 먼저 합쳤다(`ce082c7`, 충돌 없음).

### 서버 연결

- [DqApi.kt](../app/src/main/java/com/dailyquest/app/data/remote/DqApi.kt): `report`(POST `reports`), `listBlocks`, `block`(PUT), `unblock`(DELETE). DTO는 [ModerationDtos.kt](../app/src/main/java/com/dailyquest/app/data/remote/dto/ModerationDtos.kt). 다시 보내도 결과가 같아 자동 재전송을 막지 않는다.
- [UserSafety.kt](../app/src/main/java/com/dailyquest/app/data/safety/UserSafety.kt)
  - `UserSafety`: `report(target, targetId, reason, detail)`, `block`, `unblock`, `blocks()`. 신고 대상 `ReportTarget`(PROOF·USER·ROOM·MISSION)은 S-3에서 인증·방 신고도 같이 쓴다.
  - `UserSafetyRepository`(서버). 설명은 앞뒤 공백을 지우고 500자에서 자르며, 비어 있으면 보내지 않는다.
  - S-1의 `NotReadyUserSafety`("준비 중")는 없앴다. `AppContainer.userSafety`는 이제 서버 저장소다.
  - `SafetyErrorMessages`: `CANNOT_REPORT_SELF` "내가 올린 것은 신고할 수 없어요.", `CANNOT_BLOCK_SELF` "나는 차단할 수 없어요.", `USER_NOT_FOUND` "사용자를 찾을 수 없어요. 탈퇴했을 수 있어요.", `PROOF/MISSION/ROOM_NOT_FOUND`, `FORBIDDEN` "볼 수 없는 내용이라 신고할 수 없어요.", 횟수 제한, 그 밖은 공통 문구.
- `ApiErrorCode`: `CANNOT_REPORT_SELF`, `CANNOT_BLOCK_SELF`, `CANNOT_SEND_MISSION`(S-5에서 씀).

### 화면

- **신고 창**을 [ReportDialog.kt](../app/src/main/java/com/dailyquest/app/ui/safety/ReportDialog.kt)로 옮겨 공용으로 만들었다(S-3에서 인증·방 신고도 씀). 태그 `reportDialog`·`reportReason_{이름}`·`reportDetail`·`reportConfirm`·`reportCancel`.
  - 사유 8개를 두 줄씩(2×4) 보여 준다: 스팸·광고, 음란물, 폭력, 괴롭힘, 혐오, 불법, 개인정보·초상권, 기타. "개인정보·초상권 침해"는 칸에 다 들어가지 않아 화면에서는 "개인정보·초상권"으로 줄였다(서버 값 `PRIVACY`는 같다).
  - "자세한 내용 (선택)" 입력칸(500자).
  - 신고가 되면 초록 알림 "신고가 접수됐어요."(처리 결과는 앱에 오지 않으므로 접수만 알린다).
- **차단하기 버튼을 빨간색**(채움)으로: `Btn`에 `BtnStyle.Danger`(빨강 바탕·흰 글자)를 더했다.
- **차단 창 설명**: "OO님의 인증이 내 피드와 승인 대기에 보이지 않고, 인증 알림도 오지 않아요. 상대에게는 알리지 않아요."(api.md 13.2)

### 테스트

- 새 단위 테스트 `UserSafetyRepositoryTest` (5개, MockWebServer): 신고 요청 모양(주소·대상·사유·설명, 공백 정리), 빈 설명은 빼고 500자 자르기, 서버 사유 값 8개, 차단·해제·목록 주소와 응답, 오류 문구.
- `UserSafetyViewModelTest` (5개로 정리): 사유 없으면 안 보냄, 사용자 신고(사유·설명) 후 "신고가 접수됐어요.", 설명 500자·다시 열면 비움, 차단 후 나가기, 실패하면 창 유지·빨간 알림.
- UI 테스트 `UserRoomSafetyTest` (4개, 가짜 서버 `TestSafetyCalls`로 실제 저장소를 거친다): 사유·설명으로 신고(서버가 받은 값 `USER, 8, HARASSMENT, 계속 괴롭혀요`), 차단은 설명을 보여 주고 묻고 나서 방을 나감(취소하면 안 보냄), 차단 실패면 창 유지·빨간 알림, 내 방에는 버튼 없음. 모두 통과.
- `MemberStoryRingTest` 5개, `DqToastTest` 1개 그대로 통과.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 798개 모두 통과.
- 에뮬레이터 화면 확인: 빨간 차단하기 버튼, 사유 8개(2×4)와 설명 칸이 있는 신고 창, 설명이 있는 차단 창.
- 실서버 확인은 S-5에서 한다(신고는 운영자 메일로 가므로 승인받고).

## S-3. 인증·방 신고, 인증에서 차단 (2026-12-02)

백엔드가 정한 "넣을 곳"(api.md 13장 첫 줄: 인증 상세·피드, 멤버 프로필, 룸 화면 더보기 메뉴에 "신고"와 "차단") 중 남은 두 곳을 넣었다.

### 공용 신고·차단

화면마다 따로 만들지 않고 하나로 모았다. S-2의 `UserSafetyViewModel`(사람 방 전용)은 없앴다.

- [SafetyViewModel.kt](../app/src/main/java/com/dailyquest/app/ui/safety/SafetyViewModel.kt): 열린 창 `SafetyRequest`(신고: 대상·ID·제목 / 차단: 사람·이름), 사유·설명, 보내는 중, 알림, 결과 `SafetyDone`(신고함 / 차단함).
  - **인증을 신고하거나 사람을 차단하면** 그 인증(들)이 내 피드·승인 대기에서 빠지므로(api.md 13.1·13.2) `proofSync.notifyChanged`로 피드·승인 대기·미션 목록을 다시 받게 한다. 사람·방 신고는 화면에 변화가 없어 다시 받지 않는다.
- [SafetyDialogs.kt](../app/src/main/java/com/dailyquest/app/ui/safety/SafetyDialogs.kt): `rememberSafety(key) { done -> }` 한 줄로 창(신고 창·차단 확인 창)과 알림을 그린다. 차단 확인 창 태그는 `blockConfirm`·`blockCancel`(S-2의 `userBlock*`에서 바꿈).

### 넣은 곳

| 화면 | 신고 | 차단 | 받아 주면 |
|---|---|---|---|
| 사람 방(S-2) | 사람(USER) "OO님을 신고할까요?" | 그 사람 | 차단이면 이전 화면 |
| 인증 상세 | 이 인증(PROOF) "이 인증을 신고할까요?" (`proofReport`) | 올린 사람 (`proofBlockAuthor`, 빨강) | 이전 화면(목록은 다시 받음) |
| 피드 카드 ⋮ (`feedMenu-{id}`) | 이 인증 (`feedReport-{id}`) | "OO님 차단하기"(빨강, `feedBlock-{id}`) | 피드에 그대로, 목록 다시 받음 |
| 방 화면 ⋮ 메뉴 | 이 방(ROOM) "이 방을 신고할까요?" (`menuReport`, 방 나가기 위) | — | 알림만 |

- 내가 올린 인증(상세·피드 카드)에는 신고·차단을 두지 않는다. 방장이면 "방 신고하기"가 없다(서버도 409 `CANNOT_REPORT_SELF`).
- 방 ⋮ 메뉴는 원래 멤버에게만 있다. 공개 방을 둘러보는 비멤버는 방 신고를 할 곳이 없다(서버는 공개 방이면 허용). 필요하면 나중에 공개 방 미리보기에 넣는다.
- 미션 신고(MISSION)는 백엔드의 "넣을 곳"에 없어 넣지 않았다.

### 테스트

- 새 단위 테스트 `SafetyViewModelTest` (7개): 사유 없으면 안 보냄, 사람 신고(사유·설명, 목록 그대로), 인증 신고는 목록 다시 받음, 방 신고, 설명 500자·다시 열면 비움, 차단은 목록 다시 받음, 실패하면 창 유지·빨간 알림. (`UserSafetyViewModelTest`는 지움)
- 새 UI 테스트 `ProofRoomSafetyTest` (6개, 가짜 서버): 인증 상세에서 인증 신고(`PROOF 7301 SEXUAL`) 후 피드로 돌아감, 인증 상세에서 올린 사람 차단(`block:7`) 후 돌아감, 내 인증에는 버튼 없음, 피드 카드 ⋮로 신고·차단(내 카드엔 ⋮ 없음, 피드를 다시 받음), 방장 방에는 "방 신고하기" 없음, 멤버 방에서 방 신고(`ROOM 9103 HATE`).
- `UserRoomSafetyTest` 4개(태그만 바꿈) 통과.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 800개 모두 통과.
- 인증 상세·피드·방 메뉴를 쓰는 기존 UI 테스트 37개(`ProofFlowTest`, `PushNavigationUiTest`, `RoomManageFlowTest`, `SocialFeedUiTest`, `SocialNotificationUiTest`) 모두 통과.
- 에뮬레이터 화면 확인: 피드 카드 ⋮ 메뉴(신고하기 · 빨간 "OO님 차단하기"), 인증 상세 아래 신고하기 · 빨간 차단하기, 방 ⋮ 메뉴의 "방 신고하기"(방 나가기 위).

## S-4. 마이 → 차단 관리 (2026-12-02)

백엔드 권장("마이 화면에 차단 관리"). 차단 목록 `GET /users/me/blocks`, 차단 풀기 `DELETE /users/me/blocks/{userId}`(S-2에서 연결해 둠).

- 마이 첫 메뉴 묶음 맨 아래(코인 이용 내역 밑)에 "차단 관리"(`myBlocks`). 경로 `my/blocks`(`Routes.BLOCKED_USERS`, 서버 연동 화면 목록에도 넣음).
- [BlockedUsersScreen.kt](../app/src/main/java/com/dailyquest/app/ui/safety/BlockedUsersScreen.kt) (`blockedUsers`)
  - 위에 안내: "차단한 사람의 인증은 내 피드와 승인 대기에 보이지 않고, 인증 알림도 오지 않아요. 차단을 풀면 다시 보여요."
  - 한 줄에 얼굴·이름·"12월 2일 (수) 차단"·"차단 풀기"(`blocked-{id}`, `unblock-{id}`). 서버 순서(최근에 차단한 순) 그대로.
  - 비어 있으면 "차단한 사람이 없어요."(`blockedUsersEmpty`), 못 받으면 안내와 "다시 시도"(`blockedUsersError`).
  - 화면에 들어올 때마다 새로 받는다(다른 화면에서 차단했을 수 있다).
- [BlockedUsersViewModel.kt](../app/src/main/java/com/dailyquest/app/ui/safety/BlockedUsersViewModel.kt): 풀기는 확인 창 없이 바로(되돌리기 쉬움). 풀면 목록에서 빼고 초록 알림 "OO님 차단을 풀었어요.", 그 사람 인증이 다시 보이므로 피드·승인 대기 목록을 다시 받게 한다. 푸는 중에는 그 줄 버튼을 막고("푸는 중…") 두 번 눌러도 한 번만 보낸다. 실패하면 줄을 그대로 두고 빨간 알림.

### 테스트

- 새 단위 테스트 `BlockedUsersViewModelTest` (4개): 목록 받기(서버 순서), 못 받으면 안내·다시 받기, 풀면 목록에서 빼고 알림·목록 다시 받기(두 번 눌러도 한 번), 실패하면 그대로·빨간 알림.
- 새 UI 테스트 `BlockedUsersTest` (4개, 가짜 서버): 빈 목록 안내, 목록과 날짜·차단 풀기(`unblock:7`, 남은 사람 그대로), 다른 데서 차단한 사람이 다시 들어오면 보임, 풀기 실패면 줄 유지·빨간 알림. `MyRoomTest` 3개도 통과(마이 화면).
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 804개 모두 통과.
- 에뮬레이터 화면 확인: 마이 메뉴의 "차단 관리", 차단 관리 화면(안내, 두 사람, 날짜, 차단 풀기).

## S-5. 미션 보내기 문구, 실서버 확인, 전체 UI 테스트 (2026-12-02)

### 미션 보내기

- [MissionErrorMessages.kt](../app/src/main/java/com/dailyquest/app/data/mission/MissionErrorMessages.kt): `403 CANNOT_SEND_MISSION`(나를 차단한 멤버를 지정)이면 서버 문구를 그대로 보여 준다(없으면 "이 멤버에게는 미션을 보낼 수 없습니다."). 일반 403 문구("이 방의 멤버만 …")보다 먼저 본다. 미션 보내기 화면은 그대로라 다른 사람에게 다시 보낼 수 있다.
- 단위 테스트 `MissionManageApiTest.cannotSendMissionShowsTheServerMessage`, UI 테스트 `MissionFlowTest.sendMissionToAMemberWhoBlockedMeShowsTheServerMessage` 추가. `MissionFlowTest` 10개 통과.

### 실서버 확인 (검증용 계정 s9app, userId 45)

사용자 승인(차단·풀기와 신고 1건, 신고 메일은 백엔드에 미리 알림). 상대는 사용자가 고른 test101(userId 16).

PC에서 앱과 같은 요청:

| 요청 | 결과 |
|---|---|
| 차단 목록(처음) | 200 `[]` |
| `PUT /users/me/blocks/16` | 204 |
| 차단 목록 | 200, `userId 16, nickname test101, avatar(착용 7칸), blockedAt "…T05:08:34.716759Z"`(소수점 6자리) |
| 같은 사람 다시 차단 | 204 (문서대로) |
| `DELETE /users/me/blocks/16` | 204 → 목록 `[]` |
| 나(45) 차단 | 409 `CANNOT_BLOCK_SELF` |
| 나(45) 사람 신고 | 409 `CANNOT_REPORT_SELF` |
| test101 사람 신고(사유 `OTHER`, 설명 "앱 신고 기능 실서버 확인용 테스트입니다…") | 201 `reportId 1` |

- 실서버 응답을 그대로 넣은 단위 테스트(`UserSafetyRepositoryTest`의 "실서버 응답 모양을 읽는다")를 더했다. 앱의 날짜 해석은 소수점 자리 수와 관계없이 읽는다("12월 2일 (수)").

앱 화면(에뮬레이터, s9app 로그인):

- API로 test101을 다시 차단해 두고 마이 → 차단 관리를 열면 test101(실제 아바타 얼굴), "12월 2일 (수) 차단", "차단 풀기"가 보인다.
- 앱에서 "차단 풀기"를 누르면 초록 알림 "test101님 차단을 풀었어요.", "차단한 사람이 없어요.", 서버 목록도 `[]`. 확인을 마친 뒤 차단은 남아 있지 않다.
- 신고는 1건(reportId 1)만 보냈다. 취소 API가 없어 서버에 기록이 남는다.
- 인증·방 신고와 인증 화면의 차단은 실서버에서 하지 않았다(s9app은 혼자 있는 방뿐이라 다른 사람 인증이 없다). 가짜 서버 UI 테스트로 확인했다.

### 전체 UI 테스트

- 246개 중 243개 통과. 실패 3개는 이 브랜치 전부터 가끔 실패하던 것: `Avatar3dTestScreenTest` 2개(인터넷에서 아바타 파일 받기 지연), `FaceStudioTestScreenTest` 1개("Compose busy"). 두 묶음만 다시 돌리면 10개 모두 통과.
- 단위 테스트 806개 모두 통과.

## 신고하기 버튼 파란색 (2026-12-02, PR 리뷰 중)

- 앱 색에 `DQColors.Report`(`#4A7FC1`, 차분한 파랑)를 더하고 `BtnStyle.Report`(파란 바탕·흰 글씨)를 만들었다.
- 사람 방과 인증 상세의 "신고하기"를 초록 테두리 → **파란 바탕**으로. "차단하기"(빨간 바탕)와 짝을 이룬다.
- 신고 창도 같은 파랑으로 맞췄다: 위 아이콘(빨간 ✕ → 파란 ⚠ `ic_alert`), "신고하기" 확인 버튼. 차단 창과 다른 빨간 확인 창(인증 삭제, 방 나가기 등)은 그대로.
- 피드 ⋮ 메뉴의 "신고하기" 글씨는 그대로(기본 글씨색). 사유를 고른 칸의 초록 표시도 그대로.
- `UserRoomSafetyTest`, `ProofRoomSafetyTest` 10개 통과.

## 신고하기 버튼 주황색 (2026-12-02, PR 리뷰 중)

- 파랑 대신 **주황**으로 바꿨다. `DQColors.Report`를 앱에 원래 있는 주황(`DQColors.Orange`, `#E07A2F`, 회원 탈퇴 글씨 등)과 같은 색으로 두었다(새 색을 늘리지 않음).
- 사람 방·인증 상세의 "신고하기"(주황 바탕·흰 글씨), 신고 창의 위 아이콘(주황 ⚠)과 "신고하기" 확인 버튼이 함께 주황이 된다. 차단(빨강)은 그대로.
- 빌드 통과, 에뮬레이터 화면 확인(사람 방 버튼, 신고 창).
