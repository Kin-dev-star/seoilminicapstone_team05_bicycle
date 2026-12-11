# 2026-12-12 서버 API 통합 (제보·주행기록·즐겨찾기) + 앱 서버 저장 켜기

1. **한 줄 요약**: 이준민 님이 올린 server2.zip(12/09 작업)의 API 설계를 바탕으로 제보·주행기록·즐겨찾기 API를 main 서버에 통합했다. 앱은 서버 저장 스위치 3개를 켰다. 통합 서버에 실제 HTTP 요청 45건을 보내 확인했다.

2. **받은 파일 검토**

| 파일 | 내용 | 판단 |
|---|---|---|
| server2.zip (RGN5-51, 12/11) | 12/09 오후 작업. `ApiRouter`에 reports/rides/favorites, `AuthService`에 DB 넣기·빼기 함수 | 설계(주소·필드 매핑)는 채택. 코드는 아래 문제 때문에 그대로 쓰지 않음 |
| server3.zip | 12/02 기준 예전 서버 (12/09 저녁 변경 없음) + `server.properties`(DB 비밀번호) 포함 | 이준민 님 말대로 잘못 올린 파일. 쓰지 않음. 비밀번호 파일은 저장소에 넣지 않음 |

server2 코드를 그대로 쓰면 생기던 문제:
- ResultSet을 try 블록 밖으로 돌려줌 → 연결이 닫힌 뒤 읽어서 **조회가 항상 실패**
- 열 이름 오타 `longiture`, `create_at`, `rotate_mode` / 조회 결과를 `placeName` 등 camelCase 열 이름으로 읽음 (DB는 `place_name`)
- `ridesSet` 값 10개 / `?` 11개, `Double.parseDouble("longitude")`(글자 그대로), 숫자를 `MiniJson.str`로 읽음 → **등록이 항상 실패**
- `DELETE*FROM` SQL 문법 오류
- 주행기록·즐겨찾기 조회에 `WHERE kakao_id` 없음 → **남의 기록이 보임**. 삭제도 본인 확인 없음
- 등록 응답에 `item` 없음 → 앱이 `getJSONObject("item")`에서 실패
- 앱이 보내는 id `""`를 그대로 PRIMARY KEY에 넣음 → 두 번째 등록부터 중복 오류
- `catch(Exception e){}`로 오류를 삼킴
- 12/09 저녁 main 변경(예전 주소 차단, 회원 탈퇴)이 없는 버전 기준

3. **바꾼 것**

| 파일 | 내용 |
|---|---|
| `server/.../api/ReportApi.java` (새 파일) | `GET /api/reports?page=&size=`(로그인 없이, 최신순) · `GET /api/reports?id=` · `POST /api/reports`(로그인, 작성자·시각·id 서버가 채움, 위치 없으면 NULL) |
| `server/.../api/RideApi.java` (새 파일) | `GET /api/rides?limit=`(본인 것만, 최신순, 최대 200) · `POST /api/rides`(시각 검사) |
| `server/.../api/FavoriteApi.java` (새 파일) | `GET`(본인, 집→회사→기타) · `POST`(id "" 추가 / 있으면 본인 것만 수정, 집·회사 하나만, 트랜잭션) · `DELETE ?id=`(본인 것만, 없으면 404) |
| `server/.../api/ApiValues.java`, `DataTables.java` (새 파일) | 공통 도우미 / 서버 시작 시 세 테이블 자동 생성 (`backend_tables_20261202.sql`과 같은 정의) |
| `server/.../api/ApiRouter.java` | 세 API 연결 (`equals`, id는 `?id=`) |
| 앱 `AppRepositories.java` | `USE_SERVER_FOR_REPORTS/RIDES/FAVORITES = true`. 서버 인증된 로그인이 아니면 지금처럼 이 폰에 저장 |
| 앱 `MainActivity.java` | 주행 기록 서버 저장이 실패하면(서버 꺼짐 등) 이 폰에 저장해 기록을 잃지 않게 |
| `server/MainServer/test/` (새 폴더) | MySQL 없이 SQLite로 흉내 내는 API 통합 테스트 (`sh test/run_api_test.sh`) |
| `tests/check_server_api_integration.py` (새 파일, 16개), `check_background_safety_login.py` 갱신 | |

4. **확인**
- 서버 전체 컴파일 후 실제로 띄워 HTTP 요청 **35건** 통과: 제보 12 · 주행 7 · 즐겨찾기 11 · 회원 탈퇴 연동 5 (남의 데이터 안 보임·수정/삭제 404, 탈퇴 시 5개 테이블 삭제 포함)
- 앱의 실제 `ApiClient`·`JsonCodec`으로 같은 서버와 주고받기 **10건** 통과 (앱 모델로 읽히는지, 한국어 오류 문구)
- 단위 테스트 9종 237개, 정적 검사 22개 통과
- **남은 확인 (노트북)**: 실제 MySQL에서 서버 실행(테이블 자동 생성 로그 확인) → APK 빌드 → 폰 2대로 같은 계정 로그인해 제보·주행기록·즐겨찾기가 서로 보이는지 (체크리스트 S-01~S-03)
- 참고: 데스크톱 JDK에서는 로그인 없이 POST할 때 401 오류 문구 대신 "서버 오류 (HTTP 401)"가 나왔다 (JDK의 스트리밍 POST 처리 특성). 안드로이드에서는 서버 문구가 나올 것으로 보이지만 실기기 확인 필요. 앱은 로그인 전에는 제보 쓰기를 막고 있어 보통은 이 경로를 타지 않음.
