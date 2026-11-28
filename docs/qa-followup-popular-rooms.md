# 공개방 '인기' 정렬 — 조회수 기준 (API v0.15 연동)

QA 원문: "공용 방에 존재하는 인기 탭에서 인기는 조회수로 측정할거임(지원)"

## 상태
백엔드가 API v0.15에서 조회수를 지원한다. 프론트엔드 연동과 단위·계측 검증은 완료했다. 실서버 통합 확인은 아래 "테스트 결과"의 Not Run 참고.

## API v0.15 계약 (백엔드 제공 내용 기준)
- `GET /rooms`, `GET /rooms/mine`, `GET /rooms/{roomId}` 응답에 `viewCount: Long` 추가. 기존 필드는 그대로.
- `GET /rooms` 정렬
  - `sort=popularity,desc`: 조회수 내림차순, 동률이면 최근 생성한 방 우선. (`viewCount,desc`가 **아니다**.) 기존 인기 점수(7일 인증 수×2+멤버 수)는 제거됨.
  - `sort=createdAt,desc`: 최신 생성순.
- `isHot`: 공개방 조회수 상위 3개만 true, 조회수 0인 방은 제외. 앱은 서버 값을 그대로 쓴다.
- 조회수 증가: `GET /rooms/{roomId}`를 호출할 때마다 1 증가(같은 사용자 재조회·방 멤버 조회도 증가). 응답에는 증가된 값이 담긴다.
- 로컬 `backend-dq`(main `53c00c2`)에는 아직 `viewCount`가 없다(이전 버전). 제공받은 v0.15 계약을 기준으로 구현했고, 이 차이는 로컬 소스가 오래된 것으로 본다.

## 프론트엔드 연동
- 인기 탭 `RoomSort.POPULARITY` = `popularity,desc`, 신규 탭 `createdAt,desc`. 기존 코드가 이미 같은 값을 보내므로 요청 로직은 바꾸지 않았다.
- 목록은 서버 응답 순서 그대로 표시한다. 클라이언트 재정렬·점수 계산 없음. 검색어·페이지네이션·탭 전환에서도 서버 정렬 파라미터를 유지한다.
- `RoomSummaryDto`/`RoomDetailDto`에 `viewCount: Long = 0`을 추가하고 `Room.viewCount`로 매핑했다. 필드가 없는 구버전 응답과 알 수 없는 필드가 있어도 파싱된다.
- `isHot`은 서버 값만 매핑한다(앱에서 만들지 않음). 카드의 조회수 표시(`조회 N`)는 디자인 변경이 필요하고 필수가 아니어서 추가하지 않았다.

## 방 상세 중복 호출 점검 (`GET /rooms/{id}` = 조회수 +1)
| 경로 | 호출 | 조치 |
|---|---|---|
| 방 화면 진입(홈/공개방/내 방) | `RoomDetailViewModel` 생성 시 1회(백스택 항목당) | 유지. 실제 진입이므로 정상 |
| 피드/미션 탭 전환, Bottom Sheet 드래그, Recomposition | 호출 없음 | 변경 없음. 탭 전환은 계측 테스트로 확인 |
| 당겨서 새로고침 | 이전에는 상세+멤버+피드(+미션) 호출 | **상세 호출 제거**. 멤버(`GET /rooms/{id}/members`)·피드·미션만 갱신(`refreshMembers()`) |
| 미션 보내기(`SEND_ROOM_MISSION`) 진입 | 별도 `RoomDetailViewModel`을 만들어 상세 1회 추가 | **이전 방 화면의 ViewModel 재사용**. 방 화면이 없을 때(딥링크)만 자체 생성 |
| 방 관리 후(수정·강퇴·양도 등) | `refresh()`로 상세 재조회 | 유지. 서버 반영 확인에 필요 |
| 상세 조회 실패 후 "다시 시도" | 상세 재조회 | 유지 |
| 공개방 미리보기 팝업 | 팝업 생성 시 1회, 같은 팝업을 다시 열면 1회 | 유지. 사용자가 방을 다시 본 것이다. 이후 "입장하기"는 방 화면 진입이라 별도로 +1 |
| 방 꾸미기·인증 상세 진입/복귀, 앱 백그라운드 복귀 | 상세 호출 없음(방 화면 ViewModel이 백스택에 유지됨) | 변경 없음 |
| 미션 상세 로드(MEMBER 미션) | `MissionRepository.isRoomOwner()`가 방장 확인을 위해 상세 호출 | **미변경(남은 문제)**. 아래 참고 |

## 남은 문제
- 미션 상세를 열거나 새로고침할 때마다(MEMBER 미션) 방장 여부 확인을 위해 방 상세가 호출되어 조회수가 오른다. 권한 판단에 필요한 기능이라 임의로 제거하지 않았다.
- 방 관리 직후의 상세 재조회와 미리보기 팝업 재오픈도 조회수를 올린다.

## 백엔드 요청
1. 조회수를 올리지 않는 방 정보 갱신 수단. 예: `GET /rooms/{id}?countView=false` 또는 `GET /rooms/{id}/me`(내 역할·멤버 수 등 가벼운 응답). 앱은 방장 확인·관리 후 갱신·미션 상세에서 이를 사용하고, 방 진입 때만 `GET /rooms/{id}`를 호출한다.
2. (선택) 같은 사용자의 일정 시간 내 재조회는 증가시키지 않는 정책. 현재 계약("호출마다 +1")에서는 앱이 호출 횟수를 직접 통제해야 한다.

## 테스트 결과
- 단위(`testDebugUnitTest`): 719개 통과, 실패 0.
  - DTO: `viewCount` 파싱, 누락 시 0, 알 수 없는 필드 허용 (`RoomDtoSerializationTest`)
  - Repository(MockWebServer): `popularity,desc` 요청, 서버 순서·`viewCount`·`isHot` 매핑 (`RoomRepositoryTest`)
  - ViewModel(FakeApi): 서버 순서 유지, 검색·다음 페이지·신규 탭 전환 시 정렬 파라미터 유지 (`PublicRoomsViewModelTest`). 진입당 상세 1회, 세션 재방출 시 재호출 없음, `refreshMembers()`가 상세를 호출하지 않음 (`RoomDetailViewModelTest`)
- 계측(에뮬레이터, `adb install -r` + `am instrument`, 앱 데이터 보존): `RoomDetailRequestCountTest`(진입 후 피드/미션 전환에도 상세 1회, 랭킹 탭 없음), `ProofFlowTest`, `NavigationBackTest`, `MissionEmptyStateTest` 12개 통과.
- Not Run
  - 실서버 v0.15 통합 확인(조회수 증가를 유발하는 자동 호출을 하지 않음)
  - 전체 계측 스위트
  - Bottom Sheet 드래그·당겨서 새로고침 제스처의 계측 테스트(제스처는 ViewModel 호출 횟수 단위 테스트로만 확인)

