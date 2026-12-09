# 제보·주행기록·즐겨찾기 전체 형식 (앱 코드 기준)

2026-12-07 · 윤현호 → 이준민 님

- 아래 JSON은 **앱이 실제로 보내는 필드 전부**입니다 (앱 `JsonCodec.java`에서 그대로 뽑음). 필드가 빠지거나 더 붙지 않습니다.
- 모든 요청은 헤더가 같습니다.
  ```
  Content-Type: application/json; charset=utf-8
  Authorization: Bearer {세션토큰}      ← 로그인한 경우 항상 붙음. kakao_id 는 이걸로 서버가 찾음
  ngrok-skip-browser-warning: 1
  ```
- 숫자 표기: `정수`는 소수점 없음, `실수`는 소수점 있음, `밀리초`는 1970-01-01부터 지난 밀리초(예: 1796620000000).
- 응답의 `item` / `items` 안 필드 이름도 **요청과 똑같은 이름**이어야 앱이 읽습니다.

---

## 1. 제보 (`hazard_report`)

### POST /api/reports — 제보 등록 (로그인 필요)
앱이 보내는 본문 (전체):
```json
{
  "id": "",
  "title": "[공사] 노원역 사거리 자전거도로 끊김",
  "content": "공사 중이라 차도로 나가야 해요. 저녁에는 어두워서 위험합니다.",
  "placeName": "노원역 4번 출구 앞",
  "latitude": 37.6551,
  "longitude": 127.0613,
  "authorNickname": "",
  "createdAt": 0
}
```
| 필드 | 타입 | 앱이 보내는 값 | 서버가 할 일 | DB 열 |
|---|---|---|---|---|
| `id` | 문자열 | 항상 `""` | UUID 새로 만들기 | `id` |
| `title` | 문자열 | 종류가 있으면 `"[종류] 제목"` 형태 | 빈 값이면 400 | `title` |
| `content` | 문자열 | 본문 | 빈 값이면 400 | `content` |
| `placeName` | 문자열 | 장소 이름 (없으면 `""`) | 그대로 | `place_name` |
| `latitude` | 실수 | 위도 (위치 안 고르면 `0.0`) | `0`이면 NULL로 | `latitude` |
| `longitude` | 실수 | 경도 (위치 안 고르면 `0.0`) | `0`이면 NULL로 | `longitude` |
| `authorNickname` | 문자열 | 항상 `""` | `nicknameOf(kakaoId)`로 채우기 | `author_nickname` |
| `createdAt` | 밀리초 | 항상 `0` | `System.currentTimeMillis()`로 채우기 | `created_at` |
| (없음) | | | `requireUser(request)` | `kakao_id` |

서버가 돌려줄 응답:
```json
{
  "ok": true,
  "item": {
    "id": "6f1b2c3d-...-uuid",
    "title": "[공사] 노원역 사거리 자전거도로 끊김",
    "content": "공사 중이라 차도로 나가야 해요. 저녁에는 어두워서 위험합니다.",
    "placeName": "노원역 4번 출구 앞",
    "latitude": 37.6551,
    "longitude": 127.0613,
    "authorNickname": "윤현호",
    "createdAt": 1796620000000
  }
}
```

### GET /api/reports?page=0&size=20 — 목록 (로그인 필요 없음)
- 본문 없음. `page`는 0부터, `size`는 20 (앱 고정). `created_at` 최신순.
- 응답: `{"ok":true,"items":[ 위 item 과 같은 모양, ... ]}` (없으면 `"items":[]`)

### GET /api/reports?id=제보id — 하나 (로그인 필요 없음)
- 본문 없음. id는 주소 뒤 쿼리로: `GET /api/reports?id=6f1b2c3d-...` → 서버는 `request.query.get("id")`.
- 같은 `/api/reports` 주소에서 `id`가 있으면 하나, 없으면 목록으로 처리.
- 응답: `{"ok":true,"item":{ 위 item 과 같은 모양 }}`, 없으면 404 `{"ok":false,"error":"제보를 찾을 수 없습니다."}`

---

## 2. 주행기록 (`ride_record`)

### POST /api/rides — 주행 끝날 때 저장 (로그인 필요)
앱이 보내는 본문 (전체):
```json
{
  "id": "",
  "startedAt": 1796616400000,
  "endedAt": 1796617600000,
  "distanceMeters": 4820,
  "durationSeconds": 1200,
  "originName": "서일대학교",
  "destinationName": "노원역",
  "routeMode": 0,
  "arrived": true,
  "hazardZonesPassed": 2
}
```
| 필드 | 타입 | 뜻 | DB 열 |
|---|---|---|---|
| `id` | 문자열 | 항상 `""` → 서버가 UUID | `id` |
| `startedAt` | 밀리초 | 안내 시작 시각 | `started_at` |
| `endedAt` | 밀리초 | 안내 끝난 시각 | `ended_at` |
| `distanceMeters` | 정수 | 실제 달린 거리(m) | `distance_m` |
| `durationSeconds` | 정수 | 걸린 시간(초) | `duration_s` |
| `originName` | 문자열 | 출발지 이름 (없으면 `""`) | `origin_name` |
| `destinationName` | 문자열 | 목적지 이름 | `destination_name` |
| `routeMode` | 정수 | 0 안전 우선 / 1 최단 / 2 자전거도로 | `route_mode` |
| `arrived` | true/false | 목적지 도착 여부 (중간에 끄면 false) | `arrived` |
| `hazardZonesPassed` | 정수 | 지나간 사고 다발 구간 수 | `hazard_zones_passed` |
| (없음) | | `requireUser(request)` | `kakao_id` |

- 응답: `{"ok":true,"item":{ 위 10개 필드, id 는 서버가 만든 값 }}`
- 시뮬레이션 주행은 앱이 서버로 보내지 않습니다.

### GET /api/rides?limit=200 — 내 기록 (로그인 필요)
- 본문 없음. 앱 마이페이지는 `limit=200`으로 부릅니다(주간·월간 통계용) → **최대 200까지 허용**해 주세요.
- **그 사람 기록만**, `started_at` 최신순: `WHERE kakao_id = ? ORDER BY started_at DESC LIMIT ?`
- 응답: `{"ok":true,"items":[ 위 item 과 같은 모양, ... ]}`

---

## 3. 즐겨찾기 (`favorite_place`)

### POST /api/favorites — 등록·수정 (로그인 필요)
새로 등록할 때 앱이 보내는 본문 (전체):
```json
{
  "id": "",
  "type": "HOME",
  "label": "집",
  "placeName": "공릉동 OO아파트",
  "address": "서울 노원구 공릉로 123",
  "latitude": 37.6253,
  "longitude": 127.0731
}
```
수정할 때는 `id`에 등록 때 받은 값이 들어옵니다:
```json
{ "id": "a1b2c3d4-...-uuid", "type": "WORK", "label": "회사", "placeName": "...", "address": "...", "latitude": 37.5, "longitude": 127.0 }
```
| 필드 | 타입 | 뜻 | DB 열 |
|---|---|---|---|
| `id` | 문자열 | `""`이면 새로 등록, 값이 있으면 그 항목 수정 | `id` |
| `type` | 문자열 | `HOME` 또는 `WORK` (지금 화면은 이 둘만. `OTHER`는 나중용) | `type` |
| `label` | 문자열 | `HOME`이면 `"집"`, `WORK`이면 `"회사"` | `label` |
| `placeName` | 문자열 | 장소 이름 | `place_name` |
| `address` | 문자열 | 주소 (없으면 `""`) | `address` |
| `latitude` | 실수 | 위도 | `latitude` |
| `longitude` | 실수 | 경도 | `longitude` |
| (없음) | | `requireUser(request)` | `kakao_id` |

서버 처리 규칙:
1. `id`가 있으면 `WHERE id = ? AND kakao_id = ?`로 **본인 것만** 수정 (없으면 404).
2. `id`가 `""`이고 같은 사람의 같은 `type`(HOME/WORK)이 이미 있으면 **새로 넣지 말고 그 줄을 덮어쓰기** (한 사람당 집 1개, 회사 1개).
3. 그 외에는 UUID로 새로 넣기.
- 응답: `{"ok":true,"item":{ 위 7개 필드, id 는 저장된 값 }}`

### GET /api/favorites — 내 즐겨찾기 (로그인 필요)
- 응답: `{"ok":true,"items":[ 위 item 과 같은 모양, ... ]}` (그 사람 것만)

### DELETE /api/favorites?id=즐겨찾기id — 삭제 (로그인 필요)
- 본문 없음. id는 주소 뒤 쿼리로: `DELETE /api/favorites?id=...` → 서버는 `request.query.get("id")`. `WHERE id = ? AND kakao_id = ?` 로 본인 것만 삭제.
- 응답: `{"ok":true}` / 없거나 남의 것이면 404 `{"ok":false,"error":"즐겨찾기를 찾을 수 없습니다."}`

---

## 공통 오류 응답
| 상황 | HTTP | 본문 |
|---|---|---|
| 토큰 없음·만료 | 401 | `{"ok":false,"error":"로그인이 필요합니다."}` (requireUser 가 자동 처리) |
| 필수 값 빠짐 | 400 | `{"ok":false,"error":"제목을 입력해 주세요."}` |
| 없는 항목 | 404 | `{"ok":false,"error":"...를 찾을 수 없습니다."}` |
| DB 오류 | 503 | ApiRouter 가 자동 처리 |
- `error` 문장은 앱 화면에 그대로 보이니 **한국어**로 써 주세요.
