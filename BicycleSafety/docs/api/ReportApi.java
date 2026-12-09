package com.server.api;

import com.server.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 제보 게시판 API 예시 (2026-12-07). 주행기록·즐겨찾기도 같은 방식으로 만들면 됩니다.
 *
 *  GET  /api/reports?page=0&size=20   로그인 불필요, 최신순 목록  → {"ok":true,"items":[...]}
 *  GET  /api/reports?id=제보id         로그인 불필요, 하나          → {"ok":true,"item":{...}}
 *  POST /api/reports                  로그인 필요, 본문 = JSON     → {"ok":true,"item":{...}}
 *
 * 핵심
 *  - 앱이 보내는 값은 주소(?...)가 아니라 요청 본문(request.body)의 JSON 입니다. MiniJson.parseObject 로 읽습니다.
 *  - kakao_id 는 앱이 보내지 않습니다. ApiRouter.auth().requireUser(request) 가
 *    Authorization: Bearer 세션토큰 → user_session 테이블 → kakao_id 를 찾아 줍니다. 토큰이 없거나 만료면 401.
 *  - id, author_nickname, created_at 은 서버가 채웁니다 (앱이 보낸 값은 무시).
 *  - JSON 필드 이름은 앱(JsonCodec.java)과 똑같아야 합니다. DB 열 이름은 snake_case, JSON 은 camelCase.
 */
public final class ReportApi {
    private ReportApi() {}

    private static final int MAX_PAGE_SIZE = 50;

    /** ApiRouter.handle 에서 /api/reports 요청을 넘겨받음 (id 는 ?id= 쿼리) */
    public static ApiResponse handle(Context context, ApiRequest request) throws Exception {
        String p = request.path;
        String m = request.method;
        if (p.equals("/api/reports")) {
            if (m.equals("GET")) {
                // id 는 주소 뒤 ?id= 로 받음 (예: GET /api/reports?id=6f1b...). 있으면 하나, 없으면 목록
                String id = request.query.getOrDefault("id", "").trim();
                return id.isEmpty() ? list(context, request) : get(context, id);
            }
            if (m.equals("POST")) return create(context, request);
            return ApiResponse.error(405, "지원하지 않는 요청 방식입니다.");
        }
        return ApiResponse.error(404, "없는 API입니다: " + p);
    }

    /** GET /api/reports?page=0&size=20 */
    private static ApiResponse list(Context context, ApiRequest request) throws SQLException {
        int page = Math.max(0, parseInt(request.query.get("page"), 0));
        int size = Math.min(MAX_PAGE_SIZE, Math.max(1, parseInt(request.query.get("size"), 20)));
        List<Object> items = new ArrayList<>();
        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id, title, content, place_name, latitude, longitude, author_nickname, created_at "
                             + "FROM hazard_report ORDER BY created_at DESC LIMIT ? OFFSET ?")) {
            ps.setInt(1, size);
            ps.setInt(2, page * size);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(row(rs));
            }
        }
        Map<String, Object> out = ok();
        out.put("items", items);
        return ApiResponse.json(200, out);
    }

    /** GET /api/reports?id=제보id */
    private static ApiResponse get(Context context, String id) throws SQLException {
        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id, title, content, place_name, latitude, longitude, author_nickname, created_at "
                             + "FROM hazard_report WHERE id = ?")) {
            ps.setString(1, id);
            try (ResultSet rs = ps.executeQuery()) {
                if (!rs.next()) return ApiResponse.error(404, "제보를 찾을 수 없습니다.");
                Map<String, Object> out = ok();
                out.put("item", row(rs));
                return ApiResponse.json(200, out);
            }
        }
    }

    /**
     * POST /api/reports
     * 헤더: Authorization: Bearer {sessionToken}, Content-Type: application/json
     * 본문: {"id":"","title":"...","content":"...","placeName":"...","latitude":37.6,"longitude":127.07,
     *        "authorNickname":"","createdAt":0}
     */
    private static ApiResponse create(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);          // ← kakao_id 는 여기서 얻음
        Map<String, Object> body = MiniJson.parseObject(request.body.isBlank() ? "{}" : request.body);

        String title = trim(MiniJson.str(body, "title"));
        String content = trim(MiniJson.str(body, "content"));
        if (title.isEmpty()) return ApiResponse.error(400, "제목을 입력해 주세요.");
        if (content.isEmpty()) return ApiResponse.error(400, "내용을 입력해 주세요.");
        String placeName = trim(MiniJson.str(body, "placeName"));
        Double lat = dbl(body, "latitude");
        Double lng = dbl(body, "longitude");
        if (lat != null && lat == 0 && lng != null && lng == 0) { lat = null; lng = null; } // 위치 없이 쓴 제보

        String id = UUID.randomUUID().toString();
        String nickname = ApiRouter.auth().nicknameOf(kakaoId);
        long createdAt = System.currentTimeMillis();

        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO hazard_report(id, kakao_id, title, content, place_name, latitude, longitude, "
                             + "author_nickname, created_at) VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, id);
            ps.setLong(2, kakaoId);
            ps.setString(3, title);
            ps.setString(4, content);
            ps.setString(5, placeName);
            if (lat == null) ps.setNull(6, Types.DOUBLE); else ps.setDouble(6, lat);
            if (lng == null) ps.setNull(7, Types.DOUBLE); else ps.setDouble(7, lng);
            ps.setString(8, nickname == null ? "" : nickname);
            ps.setLong(9, createdAt);
            ps.executeUpdate();
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("title", title);
        item.put("content", content);
        item.put("placeName", placeName);
        item.put("latitude", lat == null ? 0.0 : lat);
        item.put("longitude", lng == null ? 0.0 : lng);
        item.put("authorNickname", nickname == null ? "" : nickname);
        item.put("createdAt", createdAt);
        Map<String, Object> out = ok();
        out.put("item", item);
        return ApiResponse.json(200, out);
    }

    // ───────── 도우미 ─────────

    /** DB 한 줄 → 앱이 읽는 JSON 필드 이름 (JsonCodec.report 와 같은 이름) */
    private static Map<String, Object> row(ResultSet rs) throws SQLException {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", rs.getString("id"));
        o.put("title", rs.getString("title"));
        o.put("content", rs.getString("content"));
        o.put("placeName", rs.getString("place_name"));
        double lat = rs.getDouble("latitude");   // NULL 이면 0.0 → 앱은 0,0 을 "위치 없음"으로 봄
        double lng = rs.getDouble("longitude");
        o.put("latitude", lat);
        o.put("longitude", lng);
        o.put("authorNickname", rs.getString("author_nickname"));
        o.put("createdAt", rs.getLong("created_at"));
        return o;
    }

    private static Map<String, Object> ok() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        return out;
    }

    /** JSON 숫자는 MiniJson 이 Long 또는 Double 로 줌 → 둘 다 받기 */
    static Double dbl(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : null;
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    static int parseInt(String s, int fallback) {
        try { return s == null ? fallback : Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return fallback; }
    }
}
