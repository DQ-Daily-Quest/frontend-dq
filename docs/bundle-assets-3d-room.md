# 앱 안 아이템 파일 + 3D 방 작업 기록

- 브랜치: `feat/bundle-assets` (main `ad7bfab`, QA 디자인 PR #21까지 반영된 지점에서 시작)
- 목표: 아바타·가구·방 파일(GLB·PNG)을 앱에 넣어 처음부터 빠르게 보이게 하고, 방을 새 10×8 정면 방 + 3D 가구로 바꾼다.
- 진행 방식: 단계마다 구현 → 단위 테스트·화면 확인 → 이 문서에 기록 → 보고 후 사용자 커밋. 전체 UI 테스트는 마지막에 한 번.

## 단계 계획

| # | 작업 | 상태 |
| --- | --- | --- |
| 0 | Git LFS 설정, 파일 넣기 | 완료 |
| 1 | 앱 안 파일 먼저 쓰기(없으면 기기 캐시 → S3) | 완료 |
| 2 | 새 방(10×8) 정보, 16칸 배치 → 10×8 변환 | 대기 |
| 3 | 3D 방 보기(방 GLB + 가구 GLB) | 대기 |
| 4 | 3D 방 꾸미기 편집(4-1 고르기 → 4-2 끌기 → 4-3 돌리기·충돌 → 4-4 넣기·빼기·저장) | 대기 |
| 5 | 실서버 확인, 옛 2D 방 정리, 전체 UI 테스트, PR | 대기 |

## 정한 것 (2026-11-29)

- Git LFS로 `app/src/main/assets/bundled/**/*.glb`, `**/*.png`를 관리(`.gitattributes`). 팀원도 `git lfs install` 필요.
- 앱 안 경로 = S3 경로: `.../amazonaws.com/items/...` → `assets/bundled/items/...`. 이름이 같아야 앱 안 파일과 이어진다.
- 가구는 3D로 그린다 → 가구 GLB도 넣음. 방은 새 `room_10x8`(정면 각도, 벽 3면, 1단위 = 1칸).
- 배치 저장은 지금처럼 0~1 비율. 칸 수만 앱에서 16×16 → 10×8. 서버는 칸 수를 모른다(백엔드 문서 8장).
- 기존 16칸 배치는 앱이 읽을 때 가장 가까운 10×8 칸으로 맞춘다(겹치면 가까운 빈칸, 자리가 없으면 빼고 남김).
- 백엔드 할 일: `room_10x8` 아이템 등록 + S3 업로드(`items/furniture/room_10x8/room_10x8.glb`·`.png`·`_thumb.png`), 기본 방 변경.

---

## 0단계. 파일 넣기

| 묶음(원본) | 넣은 것 | 개수 | 크기 |
| --- | --- | --- | --- |
| `DailyQuest_GLB_parts.zip` | 아바타 GLB(남·여) `items/avatar/boy·girl/` | 111 | 80.8MB |
| `DailyQuest_Room16_AppPack_1080.zip` | 가구 GLB, 방·가구 그림(방향 4장) `items/furniture/{code}/` | 51 + 201 | 25.0MB + 1.9MB |
| `DailyQuest_Shop_Thumbnails_512.zip` | 상점 썸네일 `…_thumb.png` | 51 | 8.2MB |
| `DailyQuest_RoomFront_10x8_Pack.zip` | 새 방 `items/furniture/room_10x8/room_10x8.glb`·`.png` | 2 | 1.7MB |
| (만듦) | 새 방 상점 썸네일 `room_10x8_thumb.png`(원본을 512×512에 여백 40px로 줄여 넣음) | 1 | 0.1MB |

- 압축 파일 414개를 S3 같은 경로와 맞대어 확인: 모두 S3에 있고 내용이 같다(MD5 = ETag).
- 새 방 묶음의 가구 GLB 50개는 Room16 묶음과 같은 파일이라 한 벌만 넣었다. 새 방 묶음의 가구 2D 그림 1,000장은 3D로 그리므로 넣지 않았다.
- 여자 아바타 GLB는 서버 상점 목록(남자 계정)에 안 잡혔지만 S3에 같은 파일이 있다.
- 아바타 상점 썸네일(`DailyQuest_Avatar_Shop_Thumbnails_512.zip`) 111장(16.8MB)을 `items/avatar/{boy|girl}/{코드}_thumb.png`로 넣었다(GLB 111개와 1:1).
  - **새로 만든 그림이라 S3에 아직 없다**(같은 이름 403, 지금 서버 `.png`와 내용 다름). 백엔드가 같은 경로로 올리고 아이템 `thumbnailUrl`을 이 주소로 바꿔야 앱이 이 파일을 쓴다. 그 전까지 상점은 지금처럼 서버의 `.png`(옛 그림)를 받는다.

---

## 1단계. 앱 안 파일 먼저 쓰기

### 무엇을 바꿨나

| 파일 | 내용 |
| --- | --- |
| `data/assets/BundledAssets.kt` (새 파일) | `BundledAssets`: S3 주소 → `bundled/` 경로, 앱 안 파일 읽기. 앱에 없거나 **Git LFS 이름표**(LFS 없이 빌드한 경우)이거나 형식이 다르면 null. `BundledFirstFetcher`: 앱 안 파일 → 없으면 원래 가져오기(기기 캐시 → S3) |
| `data/avatar/CachingAvatarModelFetcher.kt` | `AvatarModels.fetcher`가 앱 안 GLB를 먼저 쓴다. 기기 캐시는 `AvatarModels.cache` |
| `ui/decor/DecorImages.kt` | 방·가구 그림도 앱 안 PNG 먼저 |
| `ui/proof/RemoteImage.kt` | 상점 썸네일 등: 앱 안 그림이 있으면 인터넷 없이 바로(1280px 이하로 줄여 읽음) |
| `ui/shop/ShopImagePrefetch.kt` | 홈에서 미리 받기: 앱 안에 있는 그림은 건너뜀(`skip`) |

- 앱 안 파일은 기기 캐시에 다시 저장하지 않는다(두 벌이 되지 않게).
- 새 상품 등 앱에 없는 파일은 지금처럼 S3에서 받는다.
- 상점 3D 테스트 화면(디버그)은 자기 전용 캐시를 써서 파일 받기 세기 테스트에 영향 없음.

### 테스트

`BundledAssetsTest` (단위, 새 파일) — 4개: 주소 → 경로(물음표·인코딩·다른 주소·`..` 막기), 있음/없음/LFS 이름표/형식 다름, LFS 이름표 알아보기, 앱 안 파일이 있으면 받지 않고 없으면 원래대로.
`ShopImagePrefetcherTest` (단위) — 1개 추가: 앱 안에 있는 그림은 받지 않음.

| 종류 | 결과 |
| --- | --- |
| 단위 테스트 | 714개 모두 통과(709 + 새 5) |
| APK | 디버그 APK 140MB, `assets/bundled/` 417개(117.7MB, 압축 없이 저장) |

### 에뮬레이터 확인 (QA 계정, 열어 보기만)

기기 저장 캐시 세 곳(`avatar_models`, `decor_images`, `remote_images`)을 지우고 앱을 켠 뒤 홈 → 상점(아바타·가구) → 방을 열었다.

| 화면 | 결과 | 기기 캐시 |
| --- | --- | --- |
| 상점 아바타 3D | 정상(처음엔 에뮬레이터를 막 켠 직후라 몇 초 늦음) | `avatar_models` 폴더가 **아예 생기지 않음** → GLB를 하나도 받지 않음 |
| 상점 가구 썸네일 | 모두 정상 | 가구 그림은 캐시에 없음 → 앱 안 그림 |
| 방(가구 2개 배치) | 정상 | `decor_images` 폴더가 **생기지 않음** → 방·가구 그림을 받지 않음 |
| 홈 미리 받기 | | `remote_images`에 54개: 모두 **여자 아바타 상점 그림**(아직 앱에 안 넣은 PNG). 예상대로 S3에서 받음 |

- 아바타 상점 PNG를 넣으면 상점 그림도 전부 앱 안 파일로 뜬다.
- 확인 중 에뮬레이터가 켜지다 멈춰(설치가 진행되지 않음) 처음부터 다시 켜고 확인했다.
