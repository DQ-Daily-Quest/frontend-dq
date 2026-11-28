# 공개방 '인기' 정렬 — 조회수 기준 (API v0.15 + 조회수 증가 POST)

QA 원문: "공용 방에 존재하는 인기 탭에서 인기는 조회수로 측정할거임(지원)"

## 상태
백엔드 지원이 완료됐고 프론트엔드 연동·단위·계측 검증을 마쳤다. 실서버 통합 확인만 Not Run(아래 "실서버 수동 테스트").

## 백엔드 계약
- `GET /rooms`, `GET /rooms/mine`, `GET /rooms/{roomId}` 응답에 `viewCount: Long` 추가. 기존 필드는 그대로.
- `GET /rooms` 정렬
  - `sort=popularity,desc`: 조회수 내림차순, 동률이면 최근 생성한 방 우선. (`viewCount,desc`가 **아니다**.) 기존 인기 점수(7일 인증 수×2+멤버 수)는 제거됨.
  - `sort=createdAt,desc`: 최신 생성순.
- `isHot`: 공개방 조회수 상위 3개만 true, 조회수 0인 방은 제외. 앱은 서버 값을 그대로 쓴다.
- **`GET /rooms/{roomId}`는 조회수를 올리지 않는다.** 미션 상세의 방장 확인, 방 관리 후 갱신, 새로고침 등에 자유롭게 쓸 수 있다. `countView` 같은 옵션은 없다.
- **`POST /rooms/{roomId}/view`**: 로그인 필요, 본문 없음, 호출 시 조회수 +1, 성공 200 `{"roomId":3,"viewCount":129}`. 오류: 404 `ROOM_NOT_FOUND`, 403 `FORBIDDEN`(비공개 방의 비멤버).
- 로컬 `backend-dq`(main `53c00c2`)에는 아직 이 변경이 없는 이전 버전이다. 제공받은 계약을 기준으로 구현했다.

## 프론트엔드
### 정렬·목록
- 인기 탭 `RoomSort.POPULARITY` = `popularity,desc`, 신규 탭 `createdAt,desc`. 목록은 서버 순서 그대로 표시하고 클라이언트 재정렬·점수 계산은 없다. 검색어·페이지네이션·탭 전환에서도 정렬 파라미터를 유지한다.
- `RoomSummaryDto`/`RoomDetailDto`의 `viewCount: Long = 0`을 `Room.viewCount`로 매핑한다(구버전·알 수 없는 필드 허용). `isHot`은 서버 값만 사용한다. 카드의 `조회 N` 표시는 하지 않았다.

### 조회수 증가 호출 (`RoomRepository.recordRoomView` → `POST /rooms/{id}/view`)
호출 지점은 `PublicRoomsViewModel.enterRoom(roomId, navigate)` 하나뿐이다. 공개방 목록 화면에서 **실제 입장이 확정되는 순간**에만 부른다.

| 지점 | 호출 |
|---|---|
| 공개방 목록에서 이미 참여 중인 방 카드 선택(팝업 없이 바로 입장) | 1회 |
| 미리보기 팝업 "입장하기" → 이미 멤버면 바로 입장 | 1회 |
| 미리보기 팝업 "입장하기" → 참여(POST join) 성공 후 입장 | 1회 |
| 미리보기 팝업 "둘러보기" | 1회 |
| 미리보기 팝업 열기·닫기("닫기", 뒤로가기), 참여 실패 | 없음 |
| 홈 지도의 내 방, 방 내부 탭 전환·새로고침·Bottom Sheet, 미션 상세, 알림 딥링크, `GET` 상세/멤버/피드 | 없음 |

- 순서: 화면 이동(`navigate`)을 먼저 하고, POST는 Activity 범위의 ViewModel에서 비동기로 보낸다. 이동은 POST 결과를 기다리지 않는다.
- 실패(403/404/네트워크/그 외)는 조용히 무시한다. 오류 팝업·메시지 없음, 이동 차단 없음.
- 자동 재시도 없음: 앱 코드에서 재시도하지 않고, `DqApi`의 `X-DQ-No-Retry`로 OkHttp의 연결 실패 자동 재전송도 끈다.
- 중복 방지: ViewModel의 입장 래치. 한 번 처리하면 목록 화면이 다시 보일 때(`ON_RESUME`, 방에서 돌아온 경우)까지 같은 입장 이벤트를 무시한다. 빠른 연속 클릭·Recomposition으로 중복 호출되지 않는다. 목록으로 돌아가 다시 선택하면 새 진입이라 다시 1회 보낸다. 계정이 바뀌면(reset) 래치도 초기화된다.
- 응답 동기화: 성공 응답의 `viewCount`를 같은 `roomId`의 목록 카드에만 반영한다. 앱이 임의로 +1 하지 않으며 목록 순서도 바꾸지 않는다(정렬은 서버가 다음 조회 때 결정).
- 방 상세 ViewModel 생성이나 `LaunchedEffect`에서 POST를 부르지 않는다.

### 이전 커밋의 조회수 방어 코드 되돌림
GET 상세가 조회수를 올리지 않으므로 이전 커밋(`c237eb2`)의 제한을 복구했다.
- 당겨서 새로고침: 다시 `refresh()`(상세+멤버)+피드(+미션 탭이면 미션). `refreshMembers()`는 삭제.
- `SEND_ROOM_MISSION` 화면: 다시 자체 `RoomDetailViewModel`로 방 상세·멤버를 새로 받는다(최신 멤버 목록).
- 미션 상세의 `isRoomOwner()`, 방 관리 후 갱신, 미리보기 팝업 재오픈 시 갱신은 원래대로 GET을 쓴다(이전에도 변경하지 않음).
- 유지: 방 화면 진입당 상세 1회·탭 전환 시 추가 호출 없음(불필요한 중복 호출 방지 회귀 테스트 `RoomDetailRequestCountTest`).

## 테스트 결과
- 단위(`testDebugUnitTest`): 730개 통과, 실패 0.
  - `RoomRepositoryTest`(MockWebServer): POST 경로·본문 없음·Authorization, 200 파싱, 403/404 보고, 연결 끊김 후 재전송 없음(요청 1회), `popularity,desc` 요청과 서버 순서·`viewCount`·`isHot` 매핑
  - `PublicRoomsViewModelTest`(FakeApi): 목록·검색·정렬·페이징·새로고침에서 POST 없음, 입장 1회 POST, 이동이 POST 완료보다 먼저, 빠른 연속 입장 1회, 돌아온 뒤 재입장 새 POST, 403/404/네트워크 실패에도 이동·무오류·재시도 없음, 서버 `viewCount` 동기화(순서 불변), 계정 전환 후 늦은 응답 무시, 인기/신규 정렬 파라미터 회귀
  - `RoomDtoSerializationTest`, `RoomDetailViewModelTest`: `viewCount` 파싱, 새로고침이 상세+멤버를 다시 받음
- 계측(에뮬레이터, FakeApi, `adb install -r` + `am instrument`, 앱 데이터 보존): 32개 통과 — `RoomViewCountUiTest` 7개(미리보기 열기·닫기 POST 없음, 둘러보기·입장하기·참여 중 카드 각 1회, 빠른 더블 클릭 1회, 목록 복귀 후 재입장 2회, 403/404/네트워크 실패에도 입장, 내 방 입장 POST 없음), `RoomDetailRequestCountTest`, `RoomFlowTest`, `ProofFlowTest`, `NavigationBackTest`(기존 승인·거절 복귀 회귀 포함).
- Not Run: 실서버 통합 확인, 전체 계측 스위트.

## 실서버 수동 테스트 (자동 실행하지 않음)
1. 공개방 목록에서 조회수를 아는 방 하나를 고르고(예: 129) 카드를 눌러 입장한다.
2. 미리보기 팝업에서 "닫기"만 한 경우 조회수가 그대로인지 확인한다.
3. "둘러보기"/"입장하기"로 들어간 뒤 목록으로 돌아와 새로고침하면 130이 되는지 확인한다(방 안에서 탭 전환·당겨서 새로고침을 해도 130 유지).
4. 같은 방을 목록에서 다시 선택하면 131이 되는지 확인한다.
5. 조회수 상위 3개 공개방에만 HOT 표시(`isHot`)가 있고 조회수 0인 방에는 없는지 확인한다.

## 남은 문제
- 공개방 카드의 조회수 표시는 구현하지 않았다(필요하면 `Room.viewCount`로 `조회 N`을 붙이면 된다).
- 입장 직후 서버 응답의 `viewCount`는 목록 카드에만 반영되고, 정렬 순서는 다음 목록 조회 때 서버 기준으로 바뀐다.


