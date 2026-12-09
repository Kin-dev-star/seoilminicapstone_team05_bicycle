# 앱 → 서버 요청 형식 정리 (제보·주행기록·즐겨찾기)

2026-12-07 · 윤현호 → 이준민 님

## 결론 두 가지

**1. 데이터는 주소(`?...`)가 아니라 요청 본문(body)에 JSON으로 옵니다.**
- `POST /api/reports?title=...` 이런 형식이 아닙니다.
- 서버에서는 `request.body`(문자열)를 `MiniJson.parseObject(...)`로 읽으면 됩니다.
- 주소 뒤 `?`는 **목록 조회(GET)에서 페이지·개수만** 씁니다 (`request.query.get("page")`).

**2. `kakao_id`는 앱이 보내지 않습니다. 서버가 로그인 토큰으로 찾습니다.**
- 앱은 로그인 때 받은 세션 토큰을 매 요청 헤더에 `Authorization: Bearer {토큰}`으로 붙입니다.
- 서버에서는 이 한 줄이면 됩니다. 이미 `AuthService`에 만들어 둔 함수입니다.
  ```java
  long kakaoId = ApiRouter.auth().requireUser(request); // 토큰 → user_session → kakao_id. 없거나 만료면 401
  String nickname = ApiRouter.auth().nicknameOf(kakaoId); // 제보 작성자 닉네임
  ```
- 그래서 **앱이 보낸 값으로 kakao_id를 정하면 안 됩니다** (남의 이름으로 저장되는 문제).

## 실제로 오는 요청 (제보 작성 예)

```http
POST /api/reports HTTP/1.1
Authorization: Bearer 4f1c...(64자리 세션 토큰)
Content-Type: application/json; charset=utf-8
ngrok-skip-browser-warning: 1

{"id":"","title":"노원역 사거리 자전거도로 끊김","content":"공사 중이라 차도로 나가야 해요",
 "placeName":"노원역","latitude":37.6551,"longitude":127.0613,"authorNickname":"","createdAt":0}
```

서버에서 읽기:
```java
Map<String, Object> body = MiniJson.parseObject(request.body.isBlank() ? "{}" : request.body);
String title = MiniJson.str(body, "title");          // 문자열
long startedAt = MiniJson.num(body, "startedAt", 0); // 정수 (Long)
Object v = body.get("latitude");                     // 소수는 Double, 정수처럼 생기면 Long → 아래처럼
double lat = v instanceof Number ? ((Number) v).doubleValue() : 0;
boolean arrived = Boolean.TRUE.equals(body.get("arrived")); // true/false
```

## 응답 형식 (모든 API 공통)

- 성공: `{"ok":true, ...}` — 목록은 `"items":[...]`, 하나는 `"item":{...}`
- 실패: `{"ok":false,"error":"사용자에게 보여 줄 한국어 문장"}` + HTTP 상태 코드 (400 잘못된 값, 401 로그인 필요, 404 없음, 503 DB 오류)
  - `ApiResponse.error(400, "제목을 입력해 주세요.")`
- **JSON 필드 이름은 아래 표와 글자 하나까지 같아야** 앱이 읽습니다 (앱 `JsonCodec.java` 기준). DB 열은 `snake_case`, JSON은 `camelCase`.

## API 8개

### 1) 제보 `hazard_report` — 우선순위 1

| 요청 | 로그인 | 앱이 보내는 것 | 서버가 돌려줄 것 |
|---|---|---|---|
| `GET /api/reports?page=0&size=20` | 필요 없음 | 없음 | `{"ok":true,"items":[제보, ...]}` 최신순 |
| `GET /api/reports?id=제보id` | 필요 없음 | 없음 (id는 주소 뒤 `?id=`) | `{"ok":true,"item":제보}` |
| `POST /api/reports` | 필요 | 본문: 제보 JSON | `{"ok":true,"item":저장된 제보}` |

제보 JSON ↔ DB 열:

| JSON | 타입 | DB 열 | 누가 채움 |
|---|---|---|---|
| `id` | 문자열 | `id` | **서버** (UUID, 앱은 `""`을 보냄) |
| `title` | 문자열 | `title` | 앱 (빈 값이면 400) |
| `content` | 문자열 | `content` | 앱 (빈 값이면 400) |
| `placeName` | 문자열 | `place_name` | 앱 |
| `latitude` | 숫자 | `latitude` | 앱 (위치 없으면 0 → DB NULL) |
| `longitude` | 숫자 | `longitude` | 앱 |
| `authorNickname` | 문자열 | `author_nickname` | **서버** (`nicknameOf(kakaoId)`) |
| `createdAt` | 정수(밀리초) | `created_at` | **서버** (`System.currentTimeMillis()`) |
| (보내지 않음) | | `kakao_id` | **서버** (`requireUser`) |

→ **함께 보내는 `ReportApi.java`가 이 3개를 그대로 구현한 예시**입니다 (실제 서버 코드와 함께 컴파일 확인함).

### 2) 주행기록 `ride_record` — 우선순위 2

| 요청 | 로그인 | 앱이 보내는 것 | 서버가 돌려줄 것 |
|---|---|---|---|
| `GET /api/rides?limit=10` | 필요 | 없음 | `{"ok":true,"items":[내 기록, ...]}` `started_at` 최신순, `limit`개 (최대 200) |
| `POST /api/rides` | 필요 | 본문: 주행기록 JSON | `{"ok":true,"item":저장된 기록}` |

| JSON | 타입 | DB 열 | 비고 |
|---|---|---|---|
| `id` | 문자열 | `id` | **서버**가 UUID (앱은 `""`을 보냄) |
| `startedAt` | 정수(밀리초) | `started_at` | |
| `endedAt` | 정수(밀리초) | `ended_at` | |
| `distanceMeters` | 정수 | `distance_m` | |
| `durationSeconds` | 정수 | `duration_s` | |
| `originName` | 문자열 | `origin_name` | |
| `destinationName` | 문자열 | `destination_name` | |
| `routeMode` | 정수 | `route_mode` | 0 안전 우선 / 1 최단 / 2 자전거도로 |
| `arrived` | true/false | `arrived` | |
| `hazardZonesPassed` | 정수 | `hazard_zones_passed` | 지나간 사고 다발 구간 수 |
| (보내지 않음) | | `kakao_id` | `requireUser` |

- `GET`은 **그 사람 기록만**: `WHERE kakao_id = ? ORDER BY started_at DESC LIMIT ?`

### 3) 즐겨찾기 `favorite_place` — 우선순위 3

| 요청 | 로그인 | 앱이 보내는 것 | 서버가 돌려줄 것 |
|---|---|---|---|
| `GET /api/favorites` | 필요 | 없음 | `{"ok":true,"items":[내 즐겨찾기, ...]}` |
| `POST /api/favorites` | 필요 | 본문: 즐겨찾기 JSON | `{"ok":true,"item":저장된 즐겨찾기}` |
| `DELETE /api/favorites?id=즐겨찾기id` | 필요 | 없음 (id는 주소 뒤 `?id=`) | `{"ok":true}` (남의 것이면 404) |

| JSON | 타입 | DB 열 | 비고 |
|---|---|---|---|
| `id` | 문자열 | `id` | `""`이면 **새로 추가**(서버 UUID), 값이 있으면 **그 항목 수정** |
| `type` | 문자열 | `type` | `HOME` / `WORK` / `OTHER` |
| `label` | 문자열 | `label` | 예: "학교" |
| `placeName` | 문자열 | `place_name` | |
| `address` | 문자열 | `address` | |
| `latitude` | 숫자 | `latitude` | |
| `longitude` | 숫자 | `longitude` | |
| (보내지 않음) | | `kakao_id` | `requireUser` |

- `HOME`, `WORK`는 **한 사람당 1개**: 같은 사람의 같은 type이 있으면 새로 넣지 말고 그 줄을 덮어쓰기.
- 수정·삭제 때는 `WHERE id = ? AND kakao_id = ?`로 **본인 것만** 바꾸기.

## ApiRouter에 연결하는 법

`handle()`의 `/api/health` 줄 아래, 마지막 `return ApiResponse.error(404, ...)` 줄 **위에** 추가:
```java
if (p.equals("/api/reports")) return ReportApi.handle(context, request);
if (p.equals("/api/rides")) return RideApi.handle(context, request);
if (p.equals("/api/favorites")) return FavoriteApi.handle(context, request);
```
- **id는 주소 경로에 넣지 않고 `?id=` 쿼리로 받습니다** (12/09 변경). 그래서 주소는 모두 `equals`로 정확히 비교하면 되고, `startsWith`·`substring`으로 주소를 자를 필요가 없습니다.
- 서버에서 id 꺼내기: `String id = request.query.getOrDefault("id", "").trim();` (`ApiRequest`가 `?` 뒤를 이미 나눠서 디코딩해 둠)
- 같은 주소 안에서 구분: `GET /api/reports`에 `id`가 있으면 하나 조회, 없으면 목록(`page`, `size`).
- GET 요청에는 본문(body)을 넣을 수 없어서(안드로이드에서 오류) body 대신 쿼리를 씁니다.
- `requireUser`가 던지는 401, DB 오류 503은 `ApiRouter.handle`이 이미 처리합니다.

## 로그인 테이블 구조 (서버가 시작할 때 자동으로 만듦, `AuthService.ensureTables`)

```sql
CREATE TABLE IF NOT EXISTS kakao_user (
  kakao_id      BIGINT PRIMARY KEY,                      -- 카카오 회원번호
  nickname      VARCHAR(100) NOT NULL DEFAULT '',
  created_at    TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  last_login_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP
) DEFAULT CHARSET=utf8mb4;

CREATE TABLE IF NOT EXISTS user_session (
  token_hash CHAR(64) PRIMARY KEY,                       -- 세션 토큰의 SHA-256 (소문자 16진수). 토큰 자체는 저장 안 함
  kakao_id   BIGINT NOT NULL,
  created_at TIMESTAMP NOT NULL DEFAULT CURRENT_TIMESTAMP,
  expires_at TIMESTAMP NOT NULL,                         -- 로그인 후 30일
  INDEX idx_session_user (kakao_id),
  CONSTRAINT fk_session_user FOREIGN KEY (kakao_id) REFERENCES kakao_user(kakao_id) ON DELETE CASCADE
) DEFAULT CHARSET=utf8mb4;
```
- 제보·기록·즐겨찾기 테이블의 `kakao_id`는 `kakao_user`를 가리키는 외래키라, **`kakao_user`에 있는 번호만** 넣을 수 있습니다.

## 폰 없이 PC에서 테스트하는 법

진짜 토큰은 폰 앱에서 카카오 로그인해야 생기므로, **테스트용 회원 1명과 토큰 1개를 DB에 직접** 넣어서 시험합니다.

```sql
USE NKK_DATABASE;
INSERT INTO kakao_user(kakao_id, nickname) VALUES (1000000001, '테스트유저')
  ON DUPLICATE KEY UPDATE nickname = VALUES(nickname);
-- 토큰은 쉬운 말 말고 긴 아무 문자열로. 서버는 토큰의 SHA-256만 저장하므로 SHA2로 넣음
INSERT INTO user_session(token_hash, kakao_id, expires_at)
  VALUES (SHA2('여기에_아무도_모르는_긴_문자열', 256), 1000000001, DATE_ADD(NOW(), INTERVAL 1 DAY));
```

```bat
rem 목록 (로그인 불필요)
curl "http://127.0.0.1:8088/api/reports?page=0&size=20"
rem 작성 (위에서 넣은 문자열을 Bearer 뒤에)
curl -X POST http://127.0.0.1:8088/api/reports -H "Authorization: Bearer 여기에_아무도_모르는_긴_문자열" -H "Content-Type: application/json" -d "{\"title\":\"테스트\",\"content\":\"내용\",\"placeName\":\"노원역\",\"latitude\":37.6551,\"longitude\":127.0613}"
rem 토큰 없이 작성 → 401 이 나와야 정상
curl -X POST http://127.0.0.1:8088/api/reports -H "Content-Type: application/json" -d "{\"title\":\"x\",\"content\":\"y\"}"
```

**테스트가 끝나면 반드시 지우기** (이 회원의 토큰·제보·기록·즐겨찾기도 함께 지워짐):
```sql
DELETE FROM kakao_user WHERE kakao_id = 1000000001;
```
- 서버가 ngrok으로 인터넷에 열려 있어서, 테스트 토큰을 아는 사람은 그 이름으로 글을 쓸 수 있습니다. 토큰은 길게, 유효 기간은 짧게, 끝나면 삭제.
- 실제 저장이 다 되면 알려 주세요. 앱 쪽 스위치(`AppRepositories.USE_SERVER_FOR_REPORTS` 등)를 켜서 폰으로 같이 확인하겠습니다.

## 올릴 때

- 깃허브 `main` 말고 **새 브랜치**(예: `feat/server-api-junmin`)로 올려 주세요.
- `server.properties`(DB 비밀번호)는 올리지 말아 주세요.
