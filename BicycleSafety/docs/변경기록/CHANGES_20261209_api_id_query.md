# 2026-12-09 서버 API id 전달 방식: 주소 경로 → `?id=` 쿼리

1. **한 줄 요약**: 제보 상세와 즐겨찾기 삭제에서 id를 주소 뒤(`/api/reports/아이디`)에 붙이던 것을 `?id=` 쿼리로 바꿈. 서버 `ApiRouter`가 주소를 `equals`로 비교해서 예전 주소는 404가 나기 때문.

2. **바꾼 것**

| 파일 | 무엇을 | 왜 |
|---|---|---|
| `data/ServerReportRepository.java` | `GET /api/reports/아이디` → `GET /api/reports?id=아이디` | 서버가 `p.equals("/api/reports")` 하나로 목록·상세를 받고 `request.query.get("id")`로 id를 꺼내도록 |
| `data/ServerFavoriteRepository.java` | `DELETE /api/favorites/아이디` → `DELETE /api/favorites?id=아이디` | 위와 같음 |
| `docs/TEAM_INTEGRATION_GUIDE.md` | API 표 2줄을 새 형식으로, 서버 연결 방법 한 문단 추가 | 백엔드 담당(이준민)이 같은 형식으로 만들도록 |
| `tests/check_api_id_query.py` (새 파일) | 새 주소 사용, 경로 뒤 id 붙이기 없음, GET 본문 없음, 문서 형식 (29개 검사) | 기능 바꿔서 검사 추가 |

3. **왜 본문(body)이 아니라 쿼리인가**
- 안드로이드 `HttpURLConnection`은 GET 요청에 본문을 넣으면 오류가 납니다. 그래서 GET인 제보 상세는 본문으로 보낼 수 없습니다.
- 삭제도 같은 방식으로 맞춰서 서버 코드를 한 가지 방법(`request.query`)으로 통일했습니다.

4. **서버 쪽 (이준민 작업)**
```java
// ApiRouter.handle() 의 마지막 404 줄 위에
if (p.equals("/api/reports")) return ReportApi.handle(context, request);
if (p.equals("/api/rides")) return RideApi.handle(context, request);
if (p.equals("/api/favorites")) return FavoriteApi.handle(context, request);

// 각 Api 안에서
String id = request.query.getOrDefault("id", "").trim();   // GET /api/reports: 있으면 하나, 없으면 목록
// 즐겨찾기 삭제: DELETE FROM favorite_place WHERE id = ? AND kakao_id = ?
```

5. **확인**
- 서버 `ApiRequest`에 실제 요청 줄을 넣어 봄: `GET /api/reports?id=3f2a…` → 경로 `/api/reports`, id `3f2a…` / `DELETE /api/favorites?id=abc-123` → 경로 `/api/favorites`, id `abc-123`.
- 예전 주소 `GET /api/reports/3f2a…`는 지금 `ApiRouter`에서 404였음 (같은 방법으로 확인).
- 앱 `data/` 패키지 javac 컴파일 통과, `tests/check_*.py` 19개 모두 통과.
- 실기기 확인은 서버 API가 합쳐진 뒤에 (지금은 `USE_SERVER_FOR_*`가 false라 앱 동작 변화 없음).
