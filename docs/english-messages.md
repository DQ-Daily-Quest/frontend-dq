# 영어를 골랐을 때 한국어로 나오던 앱 문구 (feat/english-messages)

화면 글은 영어로 바뀌지만, 화면이 아닌 곳(오류 안내, 입력 검사, 뷰모델 알림)에는 한국어가 코드에 적혀 있었다.
서버가 보내는 글(오늘의 미션, 푸시, 알림 목록)과 사용자가 쓴 글은 이 작업에서 다루지 않는다.

| 단계 | 내용 | 상태 |
|---|---|---|
| E-1 | 공통 부분(`AppText`), 신고·차단, 화면 읽기용 글 2개, 알림 채널 이름 | 완료 |
| E-2 | 서버·네트워크 오류 안내 | 완료 |
| E-3 | 입력 검사 안내 | 완료 |

`fix/localized-message-tests`(PR #37) 위에서 시작했고, E-2 전에 main(`1a98a35`, 정식 도메인 포함)을 합쳤다.

## E-1 (2026-12-03)

- **`AppText.get(R.string.…)`**: Compose가 아닌 곳에서 지금 앱 언어의 문구를 꺼낸다. `DQApplication`이 시작할 때 한 번 연결한다.
  - 앱 언어를 정하지 않았으면 화면과 같게 휴대폰 언어를 따른다.
  - 단위 테스트에서는 한국어 `strings.xml`을 읽는다(`KoTextSource`). 그래서 한국어 문구를 확인하던 기존 테스트를 고치지 않아도 된다.
- 신고 사유 8개, 신고·차단·차단 풀기 알림 3개, 신고·차단 오류 7개.
- 화면 읽기용: 차단 관리의 "OO 아바타", 홈 지도의 "새 인증"(둘 다 원래 있던 영어 문구에 연결).
- 휴대폰 알림 설정에 보이는 이름("Daily Quest notifications").

### 테스트

- 새 단위 테스트 `EnglishStringsTest` 3개: 모든 글에 영어가 있고 한국어가 남지 않음, 값을 끼우는 자리가 두 언어에서 같음, `AppText`. 단위 테스트 813개 모두 통과.
- 새 UI 테스트 `UserRoomSafetyTest.inEnglishReportAndBlockAreInEnglish`: 사유 8개, 접수·차단 알림, 오류 안내가 영어.
- 새 도우미 `startInLanguage`: 글자로 화면을 찾는 테스트가 휴대폰 언어와 관계없이 시작한다. 신고·차단, 홈 지도, 멤버 테스트에 적용.
- 관련 UI 테스트 28개를 두 번 돌려 모두 통과. 전체 UI 테스트는 E-3까지 마친 뒤 돌린다.

## E-2 (2026-12-03)

오류 안내 93개를 `strings.xml`로 옮기고 영어를 넣었다. 한국어 글은 바꾸지 않았다(기존 테스트가 그대로 통과).

| 기능 | 파일 |
|---|---|
| 공통(네트워크·서버·횟수 제한), 로그인·가입, 소셜 로그인 | `AuthValidation.kt`의 `AuthErrorMessages`·`rateLimited`·`SocialErrorMessages` |
| 비밀번호 찾기 | `PasswordResetRepository.kt`의 `forRequest`·`forConfirm` 3개(나머지 14개는 원래 화면에서 바꾼다) |
| 방 꾸미기, 아바타, 상점, 인증, 미션, 방, 프로필·탈퇴 | 각 `…ErrorMessages` |

- 여러 곳에서 같은 글은 문구 하나를 함께 쓴다. `const val`이던 글은 꺼낼 때 언어가 정해지도록 `get()`으로 바꿨다.
- 서버 글을 그대로 보여 주는 것(`CANNOT_SEND_MISSION`, 가구 개수 제한)은 그대로다. 서버가 글을 주지 않을 때만 앱 글이 나온다.

### 테스트

- 단위 테스트 813개 모두 통과(`EnglishStringsTest`가 새 문구의 짝과 값 자리도 확인).
- `UserRoomSafetyTest`의 영어 테스트에 네트워크 오류 확인을 더했다.
- 오류 글을 쓰는 화면의 UI 테스트 103개 모두 통과.

## E-3 (2026-12-03)

입력 검사 안내와 파일 안내를 `strings.xml`로 옮기고 영어를 넣었다(새 문구 31개, 같은 글 4개는 E-2 문구를 함께 쓴다). 한국어 글은 바꾸지 않았다.

| 기능 | 파일 |
|---|---|
| 이메일, 비밀번호, 닉네임 | `AuthValidation.kt`의 `AuthValidator` |
| 닉네임·비밀번호 변경 | `ProfileValidation.kt` |
| 미션, 방, 인증 | `MissionValidation.kt`, `RoomValidation.kt`, `ProofValidation.kt` |
| 사진·영상 파일 | `ProofMedia.kt` |

- "탈퇴회원"은 화면 글이 아니라 서버의 닉네임 규칙이라 그대로 둔다.
- 코드에 남은 한국어: 개발용 시안 화면, 사용자에게 보이지 않는 내부 오류 글, 화면에서 따로 번역하는 비밀번호 찾기 안내.

### 테스트

- 단위 테스트 813개 모두 통과.
- 새 UI 테스트 `RoomFlowTest.inEnglishInputChecksAreInEnglish`: 방 이름과 초대코드 안내가 영어.
- 관련 UI 테스트 22개 모두 통과.

### 전체 UI 테스트 (2026-12-03)

- 256개 중 254개 통과.
- `DqToastTest` 실패: 영어 테스트가 앱 언어를 영어로 남긴 채 끝나서, 뒤에 돈 토스트 테스트가 "성공" 대신 "Success"를 봤다.
  `RoomFlowTest`·`UserRoomSafetyTest`가 끝날 때 한국어로 돌려놓게 고쳤다. 고친 뒤 영어 테스트 바로 다음에 토스트 테스트를 돌려 통과했고, 두 테스트 묶음과 토스트 테스트 23개도 모두 통과했다.
- `FaceStudioTestScreenTest.savedFacesShowWithoutStartingThe3dStudio` 실패: 전부터 전체 실행 때만 실패하던 테스트(따로 돌리면 통과). 이번 작업과 관계없다.
