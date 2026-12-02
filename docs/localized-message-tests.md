# 한국어·영어 지원 뒤 실패하던 단위 테스트 (fix/localized-message-tests)

main(`e123245`)에서 단위 테스트 809개 중 16개가 실패했다(2026-12-02).

## 원인

- **15개**: 한국어·영어 지원에서 뷰모델이 문구 대신 코드값(`__decor_msg_saved__` 등)을 넘기고 화면이 문구로 바꾸게 됐는데, 테스트는 예전 한국어 문구를 기대했다.
- **1개** (`SplashSloganTest`): 글은 같고 줄바꿈만 달랐다. Windows에서 `strings.xml`이 CRLF로 풀려 실패했다.

## 앱 버그 1개

코드값을 화면에서 문구로 바꾸는지 모두 확인했고, 한 곳이 빠져 있었다.

- 인증 상세에서 승인·거절하면 알림에 `__proof_notice_rejected__` 같은 **코드값이 그대로** 떴다(`ProofDetailScreen`).
- 화면 글자에 쓰던 `localizeProofDetailMessage`를 알림에도 쓰게 고쳤다.

## 테스트

- 뷰모델 테스트는 코드값을 확인하고, 사용자에게 보이는 한국어 문구는 새 도우미 `KoStrings`로 `strings.xml`에서 확인한다. 문구 검사를 없애지 않았다.
- `ProofFlowTest`: 승인한 뒤 알림에 문구가 뜨는지 확인을 더했다. 고치기 전 코드로는 실패하고 고친 뒤에는 통과한다.
- `./gradlew assembleDebug testDebugUnitTest compileDebugAndroidTestKotlin`: 통과. 단위 테스트 809개 모두 통과.
- UI 테스트는 `ProofFlowTest` 4개만 돌렸다(모두 통과). 전체 UI 테스트는 돌리지 않았다.
