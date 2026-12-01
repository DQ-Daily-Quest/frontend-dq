# 홈 지도 핀의 분홍 테두리 (fix/map-story-ring)

## 증상 (2026-12-01)

홈 마을 지도(비공개)에서 집마다 멤버 얼굴 줄의 **맨 앞 얼굴에 항상** 분홍 테두리가 있었다.
인증을 올린 사람과 관계없이 그려져서, 누가 새 인증을 올렸는지 알 수 없었다.

## 원인

[MapRoomFaces.kt](../app/src/main/java/com/dailyquest/app/ui/avatar/MapRoomFaces.kt)가 핀의 첫 얼굴(i == 0)에 무조건 분홍 테두리를 그렸다.
기존 핀 그림(`img_avatar_story_*`)의 모양을 옮기면서 테두리 조건이 없었다. 홈은 방 피드를 받지 않아서 누가 인증을 올렸는지 몰랐다.

방 화면의 멤버 얼굴(스토리 링, QA 디자인 2-1단계)은 방 피드의 `viewed`로 "내가 아직 안 본 인증이 있는 사람"에게만 분홍 테두리를 그린다.

## 고친 것

1. **방마다 새 인증을 올린 사람 찾기**: [RoomStories.kt](../app/src/main/java/com/dailyquest/app/data/proof/RoomStories.kt) `RoomStoryRepository`
   - 지도에 보이는 방들의 피드 첫 페이지를 **동시에** 받아, `viewed = false`인 인증을 올린 사람(userId)을 모은다. 방 화면과 같은 기준이다.
   - 멤버 목록과 같은 방식: 받은 결과를 기억해 두고 홈에 다시 올 때 새로 받는다. 실패한 방은 예전 결과를 그대로 둔다. 계정이 바뀌면 비운다.
   - [VillageFaces.kt](../app/src/main/java/com/dailyquest/app/ui/village/VillageFaces.kt): 멤버 목록과 피드를 함께(동시에) 받는다.
2. **올린 사람을 맨 앞으로**: `pickMapFaces(..., newPosters)` — 새 인증을 올린 사람을 핀 맨 앞(큰 얼굴)으로 옮기고 `MapMember.hasNewProof`로 표시한다. 나머지 순서는 그대로(다른 멤버 → 나).
   - 3명 넘게 있어 뒤에 가려졌던 사람도 새 인증이 있으면 앞으로 나온다.
3. **그 사람에게만 분홍 테두리**: 첫 얼굴은 44dp 그대로, 새 인증이 있을 때만 분홍 테두리(3dp). 작은 얼굴도 새 인증이 있으면 분홍 테두리(2dp). 테두리가 있는 얼굴은 상태 설명 "새 인증"(방 화면과 같은 말).
   - 새 인증이 없는 방은 테두리가 없다.
   - 방 화면에서 인증을 열어 본 뒤 홈으로 돌아오면 다시 받아 테두리가 사라진다(서버가 상세를 열 때 "봤음"을 기록한다).

## 테스트

- 단위 테스트 `RoomMemberFacesTest` 4개 추가: 올린 사람이 맨 앞·표시, 여러 명이면 원래 순서대로 앞에(가려졌던 사람도), 새 인증이 없으면 그대로, 피드에서 안 본 인증을 올린 사람만 고르기.
- UI 테스트 `HomeMapFacesTest`
  - 새 테스트: 방 9102에 서버멤버가 인증을 올리면 서버멤버가 맨 앞이고 분홍 테두리는 한 명뿐, 인증이 없는 방 9104에는 테두리 없음.
  - 기존 테스트에 "새 인증이 없으면 첫 얼굴에도 테두리 없음"을 더했다.
- `HomeMapFacesTest`, `MemberStoryRingTest` 8개 모두 통과.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 788개 모두 통과.
- 에뮬레이터 화면 확인: 인증이 있는 "서버 내 방 2"만 첫 얼굴에 분홍 테두리, 나머지 방은 테두리 없음.
- 전체 UI 테스트: 231개 모두 통과.
