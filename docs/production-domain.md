# 정식 도메인으로 바꾸기 (chore/production-domain)

백엔드가 정식 도메인 `playdailyquest.com`을 연결했다. 스토어에 올리는 빌드에는 새 주소가 들어가야 한다.
같은 서버라 계정·데이터·토큰은 그대로다. 예전 주소(`54-116-59-224.sslip.io`)도 계속 열려 있다.

| 단계 | 내용 | 상태 |
|---|---|---|
| D-1 | 서버 주소와 약관 링크 바꾸기 | 완료 |
| D-2 | 에뮬레이터에서 새 주소로 확인(로그인·방·약관 페이지) | |
| 그다음 | release 키, 서명된 AAB (키 담당을 정한 뒤) | |

## D-1. 주소 바꾸기 (2026-12-02)

| 파일 | 새 주소 |
|---|---|
| `ApiConfig.BASE_URL` | `https://api.playdailyquest.com/api/v1/` |
| `PolicyLinks.TERMS` | `https://playdailyquest.com/terms` |
| `PolicyLinks.PRIVACY` | `https://playdailyquest.com/privacy` |
| `PolicyLinks.ACCOUNT_DELETION` | `https://playdailyquest.com/account-deletion` |
| `RoomThumbnailPolicyTest` 기대값 | `https://api.playdailyquest.com/files/...` |

- 저장소에 예전 주소는 남아 있지 않다(이 문서 제외). 업로드한 사진·영상(S3) 주소는 바뀌지 않는다.
- 서버 확인(읽기만, 검증용 계정): 예전 주소에서 받은 토큰으로 새 주소의 `users/me`, `rooms/mine`을 불러도 200이고 사용자·방이 같다. 약관 페이지 세 개는 200이고 제목이 맞다.

### 테스트

- `./gradlew assembleDebug compileDebugAndroidTestKotlin`: 통과.
- 처음에는 main의 단위 테스트 16개가 실패해서, 그것부터 고쳐 합쳤다(PR #37). 그 main(`367d80a`) 위에서 다시 돌려 단위 테스트 810개 모두 통과.
- 이번에 고친 `RoomThumbnailPolicyTest`와 주소를 쓰는 `ShopApiTest`는 통과.
