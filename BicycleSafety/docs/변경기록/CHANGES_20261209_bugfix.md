# 2026-12-09 오류 수정 3건 (제보 마커 겹침 · 세션 재확인 · 서버 예전 주소 차단)

1. **한 줄 요약**: 실기기 테스트에서 나온 제보 위치 표시 겹침을 고치고, 서버 연동 전에 생길 문제 2가지(만료된 세션을 계속 쓰는 문제, 인터넷에 열린 예전 테스트 주소)를 미리 막음.

2. **바꾼 것**

| 파일 | 무엇을 | 왜 |
|---|---|---|
| `MainActivity.java` `showPlaceOnMap()` | 글자 라벨 2개(● + 이름) → 핀 아이콘 라벨 1개, 이름은 핀 위쪽(`MapGravity.TOP`), 핀 끝이 정확한 위치(anchor 0.5, 1.0) | 글자만 있는 라벨은 anchor가 적용되지 않아 이름("서울 중랑구 면목동 482-8")이 점 한가운데를 지나갔음. 내 위치 파란 점과도 모양으로 구분 |
| `res/drawable-nodpi/ic_place_focus_pin.png` (새 파일) | 파란 핀 72×96px | 위 아이콘 |
| `KakaoAuthManager.java` `revalidate()` (새 함수) | 앱 시작 시 저장된 서버 세션을 `GET /api/me`로 확인(5초 제한). 401이면 '서버 인증 안 됨'으로 바꾸고 "로그인이 만료됐어요 · 마이페이지에서 다시 로그인해 주세요" 안내. 서버 꺼짐·네트워크 오류면 그대로 둠 | 서버 DB 초기화·세션 만료 후에도 앱은 계속 '서버 인증됨'으로 믿고 401만 받던 문제 (서버 저장 스위치를 켜면 바로 드러남) |
| `MainActivity.java` `onCreate` | 위 확인 호출 1줄 | |
| `server/.../ServerConfig.java` | `legacy.enabled` 설정 추가 (기본 false) | |
| `server/.../ClientService.java` | `/api/` 이외 주소는 `legacy.enabled=false`면 404. API 처리 결과가 null이면 500 응답 | 예전 숫자 주소 `/2`(계정 테이블에 쓰기)·`/1`(데이터 읽기)가 ngrok으로 누구에게나 열려 있었음. null 응답이면 연결이 응답 없이 끊겼음 |
| `server/.../server.properties.example` | `legacy.enabled=false` 안내 추가 | TestClient로 예전 기능 시험할 때만 true |
| `tests/check_report_on_map.py` | 핀 라벨 검사 5개 추가 (13개) | |
| `tests/check_session_revalidate_legacy.py` (새 파일) | 17개 검사 | |

3. **확인**
- 서버: 전체 컴파일 후 실제로 띄워서 확인 → `/api/health` 200, `/1`·`/2...` 404 "없는 주소입니다.", `/api/reports` 404(아직 API 없음).
- 앱: 단위 테스트 9종 237개 통과, 정적 검사 20개 통과, `data/` 컴파일 통과.
- **노트북에서 빌드 확인 필요**: `MainActivity`·`KakaoAuthManager`는 카카오 SDK가 있어야 컴파일됨 (`MapGravity` import, `R.drawable.ic_place_focus_pin`).
- **실기기 확인 필요**:
  - 제보 상세 → '지도에서 보기': 핀 위에 이름이 겹치지 않고 표시되는지
  - 로그인 상태에서 서버 DB의 `user_session` 행을 지우고 앱 재실행 → 마이페이지에 만료 안내가 뜨는지
  - 서버를 끈 상태로 앱 실행 → 로그인 상태가 그대로인지

4. **이준민 님께**: 서버 API를 합칠 때 `ClientService.java`의 이 부분이 바뀌었으니 같이 반영해 주세요. ApiRouter의 처리 함수가 실수로 null을 돌려줘도 이제 연결이 끊기지 않고 500이 갑니다.
