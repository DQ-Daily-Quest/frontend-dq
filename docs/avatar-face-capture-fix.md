# 멤버 얼굴 자리에 방 사진이 나오는 버그 (fix/avatar-face-capture)

## 증상 (2026-12-01)

방 화면 "함께하는 친구" 줄에서 한 멤버의 얼굴 동그라미에 아바타 얼굴 대신 **3D 방 사진**(가구가 있는 방)이 나왔다.
앱을 다시 켜도 그대로였다.

## 원인

프로필 얼굴은 화면 맨 아래 층에 숨겨 둔 작은 3D 화면(`FaceStudioHost`, 128dp)에 아바타를 입혀서 찍는다.
찍을 때는 그 자리에 있는 TextureView를 뷰 트리에서 찾아 `getBitmap()`으로 읽는다([AvatarSnapshot.kt](../app/src/main/java/com/dailyquest/app/ui/avatar/AvatarSnapshot.kt)).

- 예전에는 숨긴 얼굴 화면의 자리와 **가장 많이 겹치는** TextureView를 골랐다.
- 3D 방(PR #24 방 화면, PR #25 마이페이지 내 방)도 TextureView로 그린다. 방 화면이 숨긴 얼굴 화면 자리를 통째로 덮으면 겹치는 넓이가 얼굴 화면과 **똑같다.**
- 넓이가 같으면 뷰 트리에서 먼저 나온 방 화면이 골라져, 얼굴 대신 방이 찍혔다.
- 찍은 사진은 기기 캐시(`cacheDir/avatar_faces`)에 저장되고 다시 찍지 않으므로, 그 착용 조합의 얼굴은 계속 방 사진으로 보였다.

방 사진 찍기(`Room3dController.capture`, 4-4)는 자리와 크기가 정확히 같은(±2px) TextureView만 고르므로 이 문제가 없다.

## 고친 것

1. **찍을 화면 고르기**: 겹친 넓이 대신 "겹친 넓이 ÷ 두 사각형을 합친 넓이"(`matchScore`, 0~1)가 가장 큰 TextureView를 고른다.
   - 숨긴 얼굴 화면은 자기 자리와 같아 1이다. 큰 방 화면이 덮기만 하면 낮다(아래 예에서 0.15).
   - 0.5보다 낮으면 찍지 않는다(찾는 화면이 아직 붙지 않았을 때 엉뚱한 화면을 찍지 않게). 이때는 실패로 처리되고 다시 시도한다.
2. **잘못 저장된 얼굴 비우기**: 얼굴 캐시 폴더를 `avatar_faces` → `avatar_faces_v2`로 바꾸고, 예전 폴더는 앱이 처음 얼굴을 찾을 때 따로(화면을 막지 않게) 지운다.
   - 업데이트 뒤 처음 한 번은 모든 얼굴을 새로 찍는다. 그동안은 기본 그림(남자·여자·사람 아이콘)이 잠깐 보인다.

## 테스트

- 새 단위 테스트 `AvatarSnapshotMatchTest` (3개)
  - 숨긴 얼굴 화면(0, 2000, 336, 2336)과 그 자리를 덮는 방 화면(0, 1800, 1080, 2500): 예전 방식(겹친 넓이)으로는 같고, 새 점수로는 얼굴 화면 1, 방 화면 약 0.15
  - 방 화면이 목록에서 먼저 나와도 얼굴 화면을 고른다
  - 안 겹치면 0, 1px 어긋나도 0.98 이상
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 784개 모두 통과.
- 얼굴 관련 UI 테스트 14개 모두 통과: `AvatarFaceTestScreenTest`, `FaceStudioTestScreenTest`, `HomeMapFacesTest`, `ProfileFaceMoreScreensTest`, `ProfileFaceScreensTest`, `ProfileFaceTest`.
- 전체 UI 테스트: 230개 중 229개 통과. 실패 1개는 가끔 실패하던 `FaceStudioTestScreenTest`("Compose busy", 이 브랜치 전에도 같은 실패가 있었다)이고, 그 테스트만 두 번 더 돌리면 2번 모두 통과한다(2개씩).
