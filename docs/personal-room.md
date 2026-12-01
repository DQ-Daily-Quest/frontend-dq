# 개인 방 (마이페이지 내 방) 작업 기록

- 브랜치: `feat/personal-room` (`feat/bundle-assets`에서 땀. 3D 방 PR을 먼저 올리고 시작, 2026-11-30).
- 목표: 사람마다 방을 하나씩 준다. 마이페이지에서 내 아바타 꾸미기와 내 방 꾸미기를 한다. 다른 사람 프로필에서도 그 사람 방을 3D로 볼 수 있다(보기만).
- 진행 방식: 단계마다 구현 → 테스트·화면 확인 → 이 문서에 기록 → 보고 후 사용자 커밋.

## 정한 것 (2026-11-30)

- 공개 범위: **다른 사람 프로필에서도 보기**(보기만, 꾸미기는 본인만). 공개 프로필(`GET /users/{userId}`)을 로그인한 누구나 볼 수 있으므로 방도 같게 한다.
- 방은 그룹 방과 같은 새 10×8 3D 방. 편집 화면·3D 보기·방 사진 찍기는 그룹 방에서 만든 것을 그대로 쓴다(불러오기·저장 대상만 "내 방").
- 놓을 수 있는 가구: 내가 가진 가구만. 그룹 방에 놓은 가구도 내 방에 또 놓을 수 있다(서로 따로).

## 백엔드에 부탁할 것 (제안, 백엔드와 맞춘 뒤 고침)

지금 서버는 그룹 방(`/rooms/{roomId}/decorations`) 단위로만 꾸미기를 저장한다. 사람마다 하나씩 있는 방이 필요하다.

| API | 내용 |
| --- | --- |
| `GET /users/me/decorations` | 내 방. 응답은 그룹 방 꾸미기와 같은 모양(`background`, `placements`, `updatedAt`, `thumbnailUrl`). 한 번도 저장 안 했으면 빈 방(`background: null`, `placements: []`). |
| `PUT /users/me/decorations` | 내 방 저장. 요청도 그룹 방과 같음(`backgroundItemId`, `placements[]`, `thumbnailUrl`). 내가 가진 아이템만, 같은 가구는 가진 개수까지. `thumbnailUrl`: 안 보내면 유지, null이면 삭제(그룹 방과 같음). |
| `GET /users/me/decorations/available` | 내 방에 놓을 수 있는 것(내가 가진 가구·배경). 그룹 방 `available`과 같은 모양(`ownerCount` = 내가 가진 개수). |
| `GET /users/{userId}/decorations` | 다른 사람 방 보기(로그인한 누구나, 읽기만). 응답은 위와 같음. 없는 사용자 `USER_NOT_FOUND` 404. |
| 방 사진 | `POST /uploads` purpose를 그룹 방과 같은 `ROOM_THUMBNAIL`로 써도 되는지, 따로 둘지. `GET /users/{userId}`(공개 프로필)에 방 사진 주소(`roomThumbnailUrl`)를 넣어 주면 목록·프로필에서 3D 없이 가볍게 보여 줄 수 있다. |

## 단계 계획

| # | 작업 | 상태 |
| --- | --- | --- |
| P-1 | 꾸미기 대상 일반화(그룹 방 / 내 방), 내 방 API 호출(위 제안 기준), 편집 화면이 내 방도 열기 | 완료 |
| P-2 | 마이페이지: 내 방 3D 카드, "방 꾸미기"·"아바타 꾸미기" 버튼 | 완료 |
| P-3 | 다른 사람 방 보기, 들어가는 곳(방 멤버 얼굴·인증 작성자) | 완료 |
| P-4 | 실서버 확인(백엔드 API가 나온 뒤), UI 테스트 | 완료 |

서버 API가 나오기 전에는 단위 테스트(가짜 서버)와 UI 테스트용 가짜 서버로 만든다. 실제 API 모양이 제안과 다르면 P-4에서 맞춘다.

## P-1. 내 방 API, 편집 화면이 내 방도 열기 (2026-11-30)

서버 API는 아직 없다. 위 "백엔드에 부탁할 것"의 모양대로 만들고, 가짜 서버(단위·UI 테스트)로 확인했다.

### 무엇을 바꿨나

| 파일 | 내용 |
| --- | --- |
| `DqApi` | `GET/PUT users/me/decorations`, `GET users/me/decorations/available`, `GET users/{userId}/decorations` |
| `DecorationsDto` | `roomId`를 빼도 읽히게(기본 0, 개인 방 응답에는 없음), 방 사진 `thumbnailUrl` 받기 |
| `DecorRepository` | `loadMine`·`saveMine`·`availableMine`·`loadUser`. 그룹 방과 같은 변환(10×8 칸, 그릴 수 없는 배치 보관)·저장 요청(방 사진 주소 포함)을 쓴다. 오류 문구에 `USER_NOT_FOUND`·`ITEM_NOT_OWNED` 추가 |
| `RoomDecorEditViewModel` | `myRoom` 모드와 `MyRoomFactory`(내 방 API로 읽고 저장, 방 사진도 올림). 개수 제한 안내가 "방 멤버가 가진" 대신 "가진 N개까지만" |
| `RoomDecorEditScreen` | 내 방이면 제목 "내 방 꾸미기", 가구가 없을 때 "가진 가구가 없어요…" |
| `Routes`·`NavGraph` | `my/room/decor`(내 방 꾸미기). 들어가는 버튼은 P-2(마이페이지) |
| UI 테스트 가짜 서버(`TestDQApplication`) | 내 방은 `TestDecorCalls.MY_ROOM`(-1), 다른 사람 방은 `userRoom(userId)` 열쇠로 저장 |

- 방 사진은 그룹 방과 같은 `POST /uploads` purpose `ROOM_THUMBNAIL`로 올린다(백엔드 답을 받으면 맞춤).
- 편집 화면·3D·저장 흐름(겹치면 막기, 실패해도 편집 유지, 나가기 확인)은 그룹 방과 같은 코드라 따로 바꾸지 않았다.

### 테스트

- `DecorRepositoryTest` 2개 추가: 내 방은 `roomId` 없는 응답도 읽고 `/users/me/decorations`에 저장(배경·10×8 값·방 사진 주소), 내가 가진 가구 목록·다른 사람 방 보기·없는 사용자 문구.
- `RoomDecorEditViewModelTest` 1개 추가: 내 방 모드 안내 문구, 저장할 때 방 번호를 쓰지 않음.

| 종류 | 결과 |
| --- | --- |
| 단위 테스트 | 772개 모두 통과(769 + 새 3) |
| 빌드 | `assembleDebug`, `compileDebugAndroidTestKotlin` 통과 |

- 에뮬레이터 확인은 하지 않았다(서버 API가 없고, 들어가는 버튼은 P-2). UI 테스트는 P-2에서 마이페이지 버튼과 함께.

## P-2. 마이페이지: 내 방 카드, 아바타·방 꾸미기 버튼 (2026-11-30)

### 무엇을 바꿨나

| 파일 | 내용 |
| --- | --- |
| `AccountScreen` (마이) | 프로필 카드 아래에 "내 방" 묶음(`myRoomSection`): 3D 내 방 카드 + "아바타 꾸미기"(테두리 버튼, `myAvatarDecorate`)·"방 꾸미기"(초록 버튼, `myRoomDecorate`) |
| `RoomDecorCard.kt` | 방 카드 그리기를 `DecorRoomCard`로 나눠 그룹 방(`RoomDecorCard`)과 내 방(`MyRoomCard`, 태그 `myRoomCard`)이 같이 쓴다. 내 방 카드에는 카드 위 꾸미기 버튼이 없고(아래 버튼 두 개), 누르면 크게 보기 |
| `RoomDecorViewModel.MyRoomFactory` | 내 방 API(`loadMine`)로 읽는다. 내 방 꾸미기에서 저장하고 돌아오면 다시 받는다 |
| `NavGraph` | `my/room/decor`를 서버 연동 화면 목록에 넣음(안 넣으면 "샘플 데이터 · 서버 미연동" 표시가 뜸, 에뮬레이터에서 발견) |

- "아바타 꾸미기"는 상점 탭으로 간다(아바타 탭: 내 아바타 미리보기, 입어 보기·착용). 따로 화면을 만들지 않았다.
- 서버에 내 방 API가 없는 동안: 카드는 빈 새 방을 보여 주고, 내 방 꾸미기는 "요청을 처리하지 못했어요"와 다시 시도를 보여 준다.

### 테스트

- 새 UI 테스트 `MyRoomTest` 3개(가짜 서버): 마이페이지 내 방 카드가 내 방 API로 읽은 가구 수를 보여 줌, "방 꾸미기" → "내 방 꾸미기"에서 가구 넣고 저장 → 내 방(`MY_ROOM`)으로 저장되고(배경 = 기본 방) 마이페이지 카드에 반영, "아바타 꾸미기" → 상점 아바타 탭.
- 함께 돌린 UI 테스트: `ProfileFlowTest`·`RoomDecorEditTest`·`RoomDecorSaveFlowTest`·`RoomDecorCardTest` — 모두 통과(37 + 새 3).

| 종류 | 결과 |
| --- | --- |
| 단위 테스트 | 772개 모두 통과 |
| UI 테스트(위 5개 클래스) | 모두 통과 |
| 빌드 | `assembleDebug`, `compileDebugAndroidTestKotlin` 통과 |

### 에뮬레이터 확인 (검증용 계정, 보기만)

- 마이: 프로필 카드 아래 "내 방" 제목, 빈 새 방 3D 카드, "아바타 꾸미기"·"방 꾸미기" 버튼이 나란히, 그 아래 통계·메뉴.
- "방 꾸미기" → 제목 "내 방 꾸미기", 서버 API가 없어 오류 안내와 다시 시도(예상대로).
- "아바타 꾸미기" → 상점 아바타 탭.

## P-3. 다른 사람 방 보기 (2026-11-30)

### 정한 것 (사용자)

- 인증 상세 화면의 작성자(얼굴·이름)를 누르면 그 사람 방.
- 방 화면 멤버 얼굴을 누르면: 그 사람이 올린 인증이 **없으면 바로 방**, **있으면 "미션 보기 / 방 보기"를 묻고** 누른 쪽으로.
  - 예전에는 테두리(스토리 링)가 있는 얼굴만 눌렸고 바로 인증 상세였다. 테두리가 없는 얼굴은 눌러도 아무 일이 없었다.

### 무엇을 바꿨나

| 파일 | 내용 |
| --- | --- |
| `UserRoomScreen` (새 파일) | "OO님의 방": 얼굴·이름 + 3D 방 카드(보기만, 누르면 크게 보기). 태그 `userRoom` |
| `RoomDecorCard.kt` | `UserRoomCard`: `GET /users/{userId}/decorations`로 읽고, 못 받으면 카드 아래 안내와 다시 시도(`userRoomError`) |
| `RoomDecorViewModel.UserRoomFactory` | 다른 사람 방 읽기 |
| `Routes`·`NavGraph` | `user/{userId}/room?name=` (서버 연동 화면 목록에도 넣음) |
| `RoomScreen` | 멤버 얼굴 누르기: 인증 없으면 바로 방, 있으면 고르기 팝업(`memberChoice`: "미션 보기" = 예전처럼 인증 상세 + 봤음 표시, "방 보기") |
| `RoomParts.MemberFace` | 테두리가 없어도 누를 수 있게 |
| `ProofDetailScreen` | 작성자 줄(`proofAuthor`)을 누르면 그 사람 방 |

- 내 얼굴을 눌러도 같은 규칙(인증이 없으면 "내이름님의 방"). 내 방을 꾸미는 곳은 마이페이지다.
- 미션 상세 화면의 인증 목록 줄("이름 · 승인됨")에는 아직 붙이지 않았다(그 줄은 인증을 여는 자리).

### 테스트

- `MemberStoryRingTest` 고침·추가(가짜 서버): 인증 있는 얼굴 → 고르기 → "미션 보기" = 인증 상세(봤음 표시 그대로), "방 보기" = 그 사람 방(인증은 열지 않음), 인증 없는 얼굴 → 바로 "서버멤버님의 방"(그 사람 방 API 호출), 인증 상세 작성자 → 그 사람 방.
- 함께 돌림: `ProofFlowTest`·`RoomFlowTest`·`MyRoomTest` — 모두 28개 통과.

| 종류 | 결과 |
| --- | --- |
| 단위 테스트 | 772개 모두 통과 |
| UI 테스트(위 4개 클래스) | 28개 모두 통과 |
| 빌드 | `assembleDebug`, `compileDebugAndroidTestKotlin` 통과 |

### 에뮬레이터 확인 (검증용 계정, 보기만)

- 방 "STEP10 검증"에서 내 얼굴(인증 없음) → 바로 "s9app님의 방": 얼굴·이름, 빈 새 방 3D. 서버 API가 없어 "요청을 처리하지 못했어요"와 다시 시도(예상대로).
- 고르기 팝업은 이 계정에 인증이 없어 화면으로는 못 봤다(UI 테스트로 확인).

## P-4. 실서버 확인 (백엔드 v0.19, 2026-12-01)

백엔드가 요청한 모양 그대로 실서버에 올렸다(API 문서 v0.19, 8.4~8.7). 다른 점과 정해진 것:

- 개인 방 응답에는 `roomId` 대신 방 주인 `userId`가 있다. P-1에서 `roomId`를 없어도 되게 해 두어 그대로 읽힌다. `DecorationsDto.userId`(선택값, 생성자 맨 뒤)를 더했다.
- 같은 가구는 하나만(한 사람이 같은 아이템을 1개만 가짐, `ownerCount` 항상 1). 넘거나 안 가진 가구는 `ITEM_NOT_OWNED`(403), 메시지에 가구 이름 → 앱은 서버 문구를 그대로 보여 준다.
- 방 사진은 `ROOM_THUMBNAIL` 그대로. 다른 방이 쓰는 사진 주소는 400이라 방마다 따로 올린다(앱은 저장할 때마다 새로 찍어 올림).
- 공개 프로필 `GET /users/{userId}`에 `roomThumbnailUrl`(그 사람 개인 방 사진). `PublicUserDto`에 받는 칸만 더했다(아직 화면에서 안 씀).
- 탈퇴·없는 사용자는 `USER_NOT_FOUND`(404).

### 실서버 확인 (검증용 계정, 사용자 허락)

| 확인 | 결과 |
| --- | --- |
| 읽기(저장 전) | 내 방 = 빈 방(`userId` 45, 모두 null), 놓을 수 있는 것 = 가구 3개 + 기본 방(모두 1개), 없는 사용자 404 `USER_NOT_FOUND`, 공개 프로필에 `roomThumbnailUrl` |
| 마이 → 방 꾸미기 | "내 방 꾸미기"에 가구 3개 "남은 1개" |
| 라운지 체어·화분 넣기, 체어 한 번 더 | 가구 2개, 두 번째 체어는 안 들어감("가진 1개까지만") |
| 저장 → 마이 | 카드에 가구 2개 |
| 서버 값 | 배경 `room_16x16`, 체어 (0.4, 0.375), 화분 (0.5, 0.375), `ownerId` 45 |
| 방 사진 | 내 방 `thumbnailUrl`과 공개 프로필 `roomThumbnailUrl`이 같은 새 주소, 400×300 JPG에 두 가구가 보임. 그룹 방(23) 사진은 그대로 |
| 방 화면에서 내 얼굴 | "s9app님의 방"에 가구 2개(`GET /users/45/decorations`) |

### 테스트

- `DecorRepositoryTest` 1개 추가: 실서버 응답 모양(`roomId` 없이 `userId`, 저장 전 null) 읽기, `ITEM_NOT_OWNED` 서버 문구.
- 단위 테스트 773개 통과.
- 전체 UI 테스트(이 브랜치 마지막에 한 번): 228개 중 227개 통과. 실패 1개는 가끔 실패하는 `FaceStudioTestScreenTest`(3D 얼굴 스튜디오 디버그 화면, 다시 돌리면 통과, 개인 방과 무관).
