# 안드로이드 기본 모양으로 뜨는 알림·창 정리 (fix/room-decor-toast)

앱 디자인과 다르게 안드로이드 기본 모양으로 뜨는 것을 모두 찾아 정리했다(2026-12-01, main `73dcb0f` 기준).
앱 안의 알림은 `DqToast`(QA 디자인 5단계), 앱 안의 창은 `DqPopup` + `DqDialogButton`이 기준이다.

## 찾은 것

### 1. 안드로이드 기본 알림(Toast): 1곳 → 고침

| 화면 | 뜨는 문구 |
|---|---|
| 방 꾸미기·내 방 꾸미기 (`RoomDecorEditScreen`) | "방을 저장했어요.", "겹치거나 방 밖으로 나간 가구 N개를 먼저 옮겨 주세요.", "앱을 업데이트해야 놓을 수 있는 가구예요.", "OO은(는) (방 멤버가) 가진 N개까지만 놓을 수 있어요.", "빈 자리가 없어요. 다른 가구를 빼거나 옮겨 주세요.", 저장 실패 안내(서버·네트워크) |

- 앱 아이콘(기본 안드로이드 로봇)이 붙은 회색 알림으로 떴다. 상점 등 다른 화면은 앱 알림을 쓴다.
- 다른 곳에는 기본 알림(`Toast.makeText`)과 스낵바가 없다(main, debug 모두).

### 2. Material 기본 대화상자(`AlertDialog`): 2곳 → 그대로 둠

| 화면 | 내용 |
|---|---|
| 회원 탈퇴 (`AccountManageScreens`) | "정말 탈퇴할까요? / 탈퇴하면 되돌릴 수 없어요." 탈퇴·취소 |
| 미션 상세 ⋮ → 삭제 (`MissionDetailScreen`) | "이 미션을 삭제할까요?" 삭제·취소 |

- 둥근 흰 창에 글자 버튼만 있는 Material 기본 모양이다. 앱 창(`DqPopup`)과 모양이 다르다.

### 3. 쓰이지 않는 기본 대화상자: 2곳

- 홈(`HomeScreen`)과 방 화면(`RoomScreen`)에 `notice` 대화상자 코드가 있다. 그런데 `notice` 값을 넣는 곳이 없어서 실제로는 뜨지 않는다.
- 다음 파일은 `AlertDialog`를 import만 하고 쓰지 않는다: `ProofDetailScreen`, `AvatarShopContent`, `HomePublicScreen`, `RoomDecorEditScreen`. 이 화면들의 창은 이미 앱이 직접 그린 창이다(`DqConfirmDialog`, `DqPopup`, 상점 상세 창, 공개 방 미리보기 창).

### 4. Material 기본 메뉴(`DropdownMenu`): 2곳 → 그대로 둠

- 미션 상세 ⋮ 메뉴("수정", "삭제")
- 방 화면 ⋮ 메뉴(방 관리). 글자는 앱 글꼴·색이지만 메뉴 상자는 Material 기본 모양이다.

### 5. 시스템이 띄우는 것: 바꿀 수 없음(바꾸지 않음)

- 푸시 알림(`PushNotifier`): 상단 알림줄. 시스템 모양이 맞다.
- 알림 권한 요청(Android 13+): 시스템 창.
- 사진·영상 고르기(`PickVisualMedia`), 카메라 촬영(`TakePicture`, 영상 촬영): 시스템 화면.

## F-1. 방 꾸미기 알림을 앱 알림으로 (2026-12-01)

- [RoomDecorEditScreen.kt](../app/src/main/java/com/dailyquest/app/ui/decor/RoomDecorEditScreen.kt): `Toast.makeText` → `LocalDqToast.current.show(...)`.
  - 앱 알림은 앱 전체에 하나라서, 저장 뒤 방 화면(또는 마이페이지)으로 돌아가도 그대로 보인다.
  - 위치는 다른 앱 알림과 같다(화면 아래쪽).
- [RoomDecorEditViewModel.kt](../app/src/main/java/com/dailyquest/app/ui/decor/RoomDecorEditViewModel.kt): `messageIsError` 추가(상점과 같은 방식).
  - 저장 성공만 초록(체크). 나머지 안내(겹침, 개수 제한, 빈자리 없음, 업데이트 필요, 저장 실패)는 빨강(느낌표).

### 테스트

- 단위 테스트: `RoomDecorSaveTest`(성공은 초록, 겹침·실패는 빨강), `RoomDecorEditViewModelTest`(개수 제한은 빨강). 781개 모두 통과.
- UI 테스트 `RoomDecorSaveFlowTest`: 저장하면 방 화면에 "방을 저장했어요." 초록 알림, 네트워크 실패면 빨간 알림이 뜨는지 확인을 더했다. 기본 알림은 UI 테스트로 확인할 수 없었는데, 앱 알림은 확인할 수 있다.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과.
