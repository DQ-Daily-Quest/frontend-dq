# 공개방 '인기' 정렬 — 조회수 기준 (Blocked: 백엔드 지원 필요)

## 현재 상태 (실제 코드 기준)
- 앱: `GET /rooms?keyword&sort&page&size`. `sort=popularity,desc`(인기) / `createdAt,desc`(신규). 서버 페이지네이션을 사용하며 앱은 목록을 재정렬하지 않는다.
- 백엔드(`RoomRepository.findPublicByPopularity`): 인기 점수 = (최근 7일 인증 제출 수 × 2) + 멤버 수, 동점은 `createdAt desc`.
- `RoomSummaryDto`와 Room 엔티티에 **조회수 필드가 없고** 조회수 집계·정렬 API도 없다.

## 결론
팀 결정(인기 = 조회수)은 서버 지원 없이 구현할 수 없다. 현재 페이지만 앱에서 재정렬하거나 memberCount 등을 조회수로 대용하면 전체 인기순이 틀리므로 앱은 변경하지 않았다.

## 백엔드 요청
1. `Room.viewCount`(Long, 기본 0) 저장, 방 상세 조회(`GET /rooms/{id}`) 시 증가(중복 방지 정책 포함).
2. `RoomSummaryDto`, `RoomDetailDto`에 `viewCount: Long` 추가.
3. `GET /rooms`의 `sort=viewCount,desc` 지원: `order by viewCount desc, createdAt desc, id desc`. keyword·pagination과 함께 DB에서 정렬.
4. 완료 후 앱은 `RoomSort.POPULARITY`의 param을 `viewCount,desc`로 바꾸고 DTO 필드를 매핑한다.

