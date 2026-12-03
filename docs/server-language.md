# 서버에서 오는 글도 앱 언어로 (feat/server-language)

앱에서 영어를 골라도 서버가 만드는 글(오늘의 미션, 푸시·알림 목록, 상품 이름, 비밀번호 찾기 메일)은 한국어로 온다.
서버가 사용자 언어를 모르기 때문이다. 앱이 언어를 알려 주고, 서버가 그 언어로 글을 만들어야 한다.

| 단계 | 내용 | 상태 |
|---|---|---|
| L-1 | 모든 서버 요청에 `Accept-Language` 헤더 | 완료 |
| L-2 | 서버 글을 그대로 보여 주던 오류 2개(미션 보내기 불가, 가구 개수 제한)를 앱 문구로 | 완료 |
| L-3 | 로그인·언어 변경 때 서버에 언어 저장(푸시용) | 완료 |
| L-4 | 언어 메뉴가 실제 화면 언어를 보게(영어 폰에서 한국어로 못 바꾸던 버그) | 완료 |
| L-5 | 언어를 바꾸면 받아 둔 서버 글(오늘의 미션, 상품 이름)을 다시 받기 || 완료 |

백엔드에 부탁한 것: 요청 언어 읽기, `users.language` 저장, 푸시·알림 목록·오늘의 미션·상품 이름·메일을 언어별로.
백엔드 반영(api.md v0.22~v0.24, 2026-12-03 실서버): `Accept-Language: en`이면 상품 이름(`name`)과 오늘의 미션 내용(`content`)이 영어, `PUT /users/me/language`로 저장한 언어로 푸시·알림 글을 만듦(만들 때 언어로 저장, 예전 알림은 그대로), 비밀번호 찾기 메일도 영어. 오류 `message`는 한국어 그대로.
지원 언어는 `ko`, `en`이고 그 밖의 값이나 값이 없으면 `ko`.

## L-1 (2026-12-03)

- `LanguageInterceptor`: 모든 요청에 `Accept-Language: ko|en`을 붙인다. 토큰 갱신 요청도 포함한다.
  - 요청마다 언어를 다시 읽으므로 앱 안에서 언어를 바꾸면 다음 요청부터 바뀐다.
  - 요청에 이미 언어가 있으면 바꾸지 않는다.
- 헤더 언어는 **실제 화면 언어**와 같다(`AppText.language()`).
  - 앱 언어를 골랐으면 그 언어, 고르지 않았으면 휴대폰 언어.
  - 영어 글은 `values-en`에만 있으므로 영어가 아니면(일본어 폰 등) 화면과 같게 `ko`.
  - 저장된 앱 언어(`AppLocaleManager`)를 쓰지 않는 이유: 처음 켤 때 저장된 값은 한국어인데 Android 13 이상에서는 화면이 휴대폰 언어로 나와서 둘이 다를 수 있다.
- 서버가 아직 헤더를 읽지 않으므로 지금은 달라지는 것이 없다.

### 테스트

- 새 단위 테스트 `LanguageHeaderTest` 3개: 토큰 갱신을 포함한 모든 요청에 언어가 붙음, 언어를 바꾸면 다음 요청부터 바뀜, 이미 있는 언어는 그대로. 단위 테스트 816개 모두 통과.
- 새 UI 테스트 `ServerLanguageTest`: 화면을 영어·한국어로 바꿨을 때 헤더 언어가 같이 바뀜. 통과.

## L-2 (2026-12-03)

서버 오류 글은 한국어로만 온다. 앱이 서버 글을 그대로 보여 주던 곳을 바꿨다.

| 오류 | 서버 글 | 바꾼 뒤 |
|---|---|---|
| 미션 보내기 불가(`CANNOT_SEND_MISSION`, 나를 차단한 멤버) | 늘 "이 멤버에게는 미션을 보낼 수 없습니다." | 언제나 앱 문구(내용이 같다) |
| 가구 개수 제한(`ITEM_NOT_OWNED_IN_ROOM`, `ITEM_NOT_OWNED`) | 가구 이름과 개수가 들어 있다 | 한국어 화면은 지금처럼 서버 글, 영어 화면은 앱 문구 |

- 가구 개수 제한은 앱이 저장 전에 먼저 막아서 거의 나오지 않는다.
- 백엔드가 `Accept-Language`로 오류 글을 영어로 주게 되면, 영어 화면에서도 서버 글(가구 이름 포함)을 쓰도록 되돌릴 수 있다.

### 테스트

- 단위 테스트 816개 모두 통과(미션 오류 테스트를 앱 문구 기준으로 고침, 가구 오류의 영어 화면 확인을 더함).
- 새 UI 테스트 `MissionFlowTest.inEnglishSendMissionToAMemberWhoBlockedMeIsInEnglish`. `MissionFlowTest` 전체와 토스트 테스트 13개 모두 통과.
- `MissionFlowTest`도 끝날 때 한국어로 돌려놓는다(영어 테스트가 뒤 테스트에 영향을 주지 않게).

## L-3 (2026-12-03)

- `LanguageRegistrar`: 지금 화면 언어를 로그인한 계정에 저장한다(`PUT /users/me/language`, api.md 3.8). 푸시 토큰 등록(`PushTokenRegistrar`)과 같은 방식이다.
  - 로그인·계정 변경 때, 그리고 앱으로 돌아올 때(`MainActivity`의 onResume) 보낸다.
  - 앱 안이나 휴대폰 설정에서 언어를 바꾸면 화면이 다시 열리며 onResume을 거치므로 따로 부르지 않는다.
  - 같은 계정에 같은 언어를 이미 보냈으면 보내지 않는다. 실패하면 다음 때 다시 보낸다. 로그아웃하면 기록을 비운다.
- UI 테스트의 가짜 서버(`TestDQApplication`)에 언어 저장을 더했다(`TestNotificationCalls.languages`).

### 테스트

- 새 단위 테스트 `LanguageRegistrarTest` 4개. 단위 테스트 820개 모두 통과.
- `ServerLanguageTest.changingTheLanguageSavesItOnTheServer`: 영어·한국어로 바꾸면 차례로 서버에 저장. `ServerLanguageTest`와 토스트 테스트 3개 모두 통과.
- 실서버(확인용 계정): 영어 화면에서 오늘의 미션이 영어("Snap today's outfit (OOTD)"), 서버에 저장된 언어가 `en`. 확인 뒤 `ko`로 되돌렸다.

### 찾은 버그 (이번 작업 전부터 있음)

- 영어 휴대폰에서 처음 켜면 화면은 영어인데 언어 메뉴(홈의 지구 모양)에 "한국어 ✓"가 표시되고, 한국어를 눌러도 바뀌지 않는다.
- 원인: `AppLocaleManager.currentLocaleTag()`가 앱 언어를 고르지 않았을 때 실제 화면 언어가 아니라 저장된 기본값 `ko`를 돌려준다. 언어 메뉴는 "이미 한국어"라고 보고 아무것도 하지 않는다.
- 설정 화면(My → 언어)은 이 확인 없이 바로 바꾸므로 바뀌지만, 체크 표시는 똑같이 틀린다.

## L-4 (2026-12-03)

L-3에서 찾은 언어 메뉴 버그를 고쳤다.

- `AppLocaleManager.currentLocaleTag()`: 앱 언어를 고른 적이 없으면 저장된 기본값(`ko`) 대신 **실제 화면 언어**를 돌려준다(영어 폰이면 `en`, 그 밖은 `ko`).
- 언어 메뉴(홈·로그인 화면의 지구 모양)와 설정 화면(My → 언어)의 체크 표시가 화면과 맞고, 영어 폰에서 처음 켜도 한국어로 바꿀 수 있다.
- 처음 켤 때 어떤 언어로 시작할지(휴대폰 언어 / 늘 한국어)는 그대로 두었다. 지금은 Android 13 이상에서 휴대폰 언어를 따른다.

### 테스트

- 새 UI 테스트 `LanguageSettingsUiTest.withNoChosenLanguageTheMenuFollowsThePhoneLanguageAndCanSwitch`: 앱 언어를 지운 상태(휴대폰 언어를 따름)에서 메뉴가 휴대폰 언어를 지금 언어로 보고, 다른 언어를 누르면 바뀐다.
  - 고치기 전 코드로 돌리면 실패한다("en이어야 하는데 ko"). 고친 뒤 통과.
- `LanguageSettingsUiTest`, `ServerLanguageTest`, 토스트 테스트 9개 모두 통과. 단위 테스트 820개 모두 통과.
- 실서버(확인용 계정): 영어 화면에서 메뉴가 "English ✓", 한국어를 누르면 화면이 한국어로 바뀌고 서버에 저장된 언어도 `ko`.

### 찾은 문제 (L-5에서 고침)

- 언어를 바꿔도 이미 받아 둔 서버 글은 그대로다. 한국어로 바꾼 뒤에도 홈의 오늘의 미션이 영어("Snap today's outfit (OOTD)")로 남았다.
- 화면은 다시 열리지만 뷰모델과 저장소가 받아 둔 데이터를 그대로 쓰기 때문이다.

## L-5 (2026-12-03)

- `LanguageChangeDetector`: 마지막으로 본 화면 언어를 앱 범위(`AppContainer`)에 기억한다. 언어를 바꾸면 화면이 다시 만들어져 화면 안의 기록은 사라지기 때문이다.
- `MainActivity`의 onResume: 화면 언어가 지난번과 다르면 받아 둔 목록을 다시 받는다.
  - 미션 쪽(`proofSync` 신호): 내 미션·방 미션·미션 상세·피드·인증 목록(오늘의 미션 내용).
  - 상점·인벤토리 목록(상품 이름).
  - 꾸미기·아바타 착용 화면은 들어갈 때마다 새로 받으므로 따로 하지 않았다. 언어는 홈·로그인·My 화면에서 바꾼다.

### 테스트

- 새 단위 테스트 `LanguageChangeDetectorTest`. 단위 테스트 821개 모두 통과.
- 새 UI 테스트 `ServerLanguageTest.changingTheLanguageReloadsServerText`: 언어를 바꾸면 미션 목록과 상점 목록을 다시 받음.
- `LanguageSettingsUiTest.withNoChosenLanguage…`(L-4)가 `ServerLanguageTest` 뒤에 돌면 실패했다. 앱이 아니라 테스트가 휴대폰 언어를 잘못 읽은 것이었다(`Resources.getSystem()`이 앞 테스트가 고른 앱 언어의 영향을 받음). `LocaleManagerCompat.getSystemLocales()`로 고치고, 실패하면 화면 언어·상태가 보이게 했다.
  - 같은 조합(언어 테스트 2묶음 + 토스트 테스트 10개)을 두 번, `LanguageSettingsUiTest`만 한 번 돌려 모두 통과.
- 실서버(확인용 계정): 영어 → 한국어로 바꾸자 홈의 오늘의 미션이 바로 "오늘의 OOTD 찍기"로 바뀜. 영어로 바꾼 뒤 상점 상품 이름이 영어("Ivory Skin", "Basic Hair"). 확인 뒤 서버 언어를 `ko`로 되돌렸다.

## 전체 UI 테스트 (2026-12-03)

- 261개 중 259개 통과.
- 실패 2개는 `Avatar3dTestScreenTest`(`puttingOnHatFetchesOnlyHat`, `reselectedOutfitComesFromCache`): 실제 인터넷에서 3D 모델을 받는 테스트로, 받기가 늦거나 실패했다("불러오는 중…", "실패: hair, top"). 전부터 가끔 실패하던 테스트이고 이번 작업과 관계없다.
  - 그 묶음만 다시 돌려 8개 모두 통과.
