# 2026-12-09 로그아웃 후 재로그인 · 회원 탈퇴 · 새 로고

1. **한 줄 요약**: 로그아웃하고 다시 로그인하면 카카오톡이 같은 계정으로 바로 들어가던 것을 계정 선택 화면부터 거치게 바꾸고, 마이페이지에 회원 탈퇴를 추가하고, 앱 아이콘을 팀 최종 로고로 바꿈.

2. **바꾼 것**

| 파일 | 무엇을 | 왜 |
|---|---|---|
| `KakaoAuthManager.java` | 로그아웃·탈퇴 때 '다음엔 계정 선택' 표시 저장 → 다음 로그인은 `loginWithKakaoAccount(…, Prompt.SELECT_ACCOUNT)`. 로그인 성공하면 표시 지움 | 카카오톡 로그인은 카카오톡에 로그인된 계정으로 바로 통과돼서, 로그아웃해도 다른 계정을 고를 기회가 없었음 |
| `KakaoAuthManager.java` `withdraw()` | ① 서버 인증 세션이면 `DELETE /api/me` (실패·연결 안 됨·만료면 여기서 멈추고 아무것도 안 지움) ② 카카오 `unlink` ③ 이 폰의 로그인·즐겨찾기·주행 기록·제보 삭제 | 개인정보를 받는 서비스라 탈퇴(데이터 삭제) 수단 필요. 카카오 `unlink`는 연결만 끊고 서비스 탈퇴는 직접 구현해야 함 |
| `MainActivity.java` | `onKakaoWithdrawRequested()` — 처리 중 표시, 결과 문구 | |
| `BikeUiBridge.kt`·`BikeApp.kt`·`MainScreen.kt` | `onKakaoWithdraw` 연결. 마이페이지 맨 아래 작은 '회원 탈퇴' + 확인 창("되돌릴 수 없어요", 취소/탈퇴하기). 로그인 상태가 바뀌면 기록·즐겨찾기 다시 읽기 | 탈퇴 후에도 지운 기록이 화면에 남아 보이지 않게 |
| 서버 `ApiRouter.java` | `DELETE /api/me` (본인 확인 후) | |
| 서버 `AuthService.java` `deleteUser()` | 제보·주행기록·즐겨찾기·세션·회원 5개 테이블을 한 트랜잭션으로 삭제, 아직 없는 테이블은 건너뜀 | 중간에 실패하면 전부 되돌림 |
| `res/drawable-nodpi/bike_launcher_foreground.png`, `values/bike_colors.xml`, `mipmap-*/ic_launcher*.webp` | 팀 최종 로고(김석현 RGN5-40, 로고4)로 교체. 그림 오른쪽 아래 생성 도구 표시(✦) 제거, 바깥 테두리 선 제거, 원형·둥근 사각 마스크 안전 영역(66dp) 안에 자전거가 들어가게 71% 크기로 배치, 배경 남색 #091A38 | |
| `tests/check_relogin_withdraw_logo.py` (새 파일, 22개), `check_background_safety_login.py`·`check_session_revalidate_legacy.py` 갱신 | | |

3. **확인**
- 서버: 컴파일 + 실행 → `DELETE /api/me` 토큰 없음 401, `PUT /api/me` 405. 실제 DB 삭제는 노트북 MySQL에서 확인 필요.
- 정적 검사 21개 통과.
- **노트북 빌드 확인 필요**: `Prompt`(com.kakao.sdk.auth.model) import, `loginWithKakaoAccount(context, prompts, callback)` 호출(카카오 문서상 @JvmOverloads), Compose `Dialog`.
- **실기기 확인 필요**:
  - 로그아웃 → 카카오 로그인: 카카오계정 '계정 선택' 화면이 뜨는지
  - 회원 탈퇴 → 확인 창 → 탈퇴: 로그인 풀림, 즐겨찾기·주행 기록 비워짐, 다음 로그인 때 동의 화면부터 다시 나오는지
  - 서버를 끈 상태에서 탈퇴: "서버에 연결할 수 없어 탈퇴하지 못했어요"가 뜨고 아무것도 안 지워지는지
  - 홈 화면 아이콘이 새 로고로 바뀌었는지 (앱을 지우고 다시 설치해야 바로 보이는 기기도 있음)

4. **참고**: 12/9부터 기능 동결이라, 회원 탈퇴는 "개인정보 삭제 수단 보완"으로 기록함.
