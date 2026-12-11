package com.server.api;

import com.server.Context;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

/**
 * 주행 기록 API (2026-12-12 통합: 이준민 12/09 server2 의 rides() 설계를 바탕으로 윤현호가 AI(Claude)를 활용해 작성).
 *
 *  GET  /api/rides?limit=200   로그인 필요, 내 기록만 최신순  → {"ok":true,"items":[...]}
 *  POST /api/rides             로그인 필요, 본문 = JSON       → {"ok":true,"item":{...}}
 *
 *  - 다른 사람 기록이 보이지 않게 모든 조회에 WHERE kakao_id = ? (kakao_id 는 세션 토큰으로 서버가 얻음)
 *  - id 는 서버가 만듦 (앱은 "" 로 보냄)
 *  - JSON 이름은 앱 JsonCodec.ride 와 같음: startedAt, endedAt, distanceMeters, durationSeconds,
 *    originName, destinationName, routeMode, arrived, hazardZonesPassed
 */
public final class RideApi {
    private RideApi() {}

    private static final int MAX_LIMIT = 200;

    public static ApiResponse handle(Context context, ApiRequest request) throws Exception {
        if (!request.path.equals("/api/rides")) return ApiResponse.error(404, "없는 API입니다: " + request.path);
        if (request.method.equals("GET")) return list(context, request);
        if (request.method.equals("POST")) return create(context, request);
        return ApiResponse.error(405, "지원하지 않는 요청 방식입니다.");
    }

    /** GET /api/rides?limit=200 */
    private static ApiResponse list(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);
        int limit = Math.min(MAX_LIMIT, Math.max(1, ApiValues.parseInt(request.query.get("limit"), 50)));
        List<Object> items = new ArrayList<>();
        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(
                     "SELECT id, started_at, ended_at, distance_m, duration_s, origin_name, destination_name, "
                             + "route_mode, arrived, hazard_zones_passed FROM ride_record "
                             + "WHERE kakao_id = ? ORDER BY started_at DESC LIMIT ?")) {
            ps.setLong(1, kakaoId);
            ps.setInt(2, limit);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(row(rs));
            }
        }
        Map<String, Object> out = ApiValues.ok();
        out.put("items", items);
        return ApiResponse.json(200, out);
    }

    /** POST /api/rides  본문: {"id":"","startedAt":...,"endedAt":...,"distanceMeters":...,...} */
    private static ApiResponse create(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);
        Map<String, Object> body = ApiValues.body(request);

        long startedAt = ApiValues.lng(body, "startedAt", 0);
        long endedAt = ApiValues.lng(body, "endedAt", 0);
        if (startedAt <= 0 || endedAt < startedAt) return ApiResponse.error(400, "주행 시작·종료 시각이 올바르지 않습니다.");
        int distance = Math.max(0, ApiValues.integer(body, "distanceMeters", 0));
        int duration = Math.max(0, ApiValues.integer(body, "durationSeconds", 0));
        String origin = ApiValues.cut(MiniJson.str(body, "originName"), 200);
        String destination = ApiValues.cut(MiniJson.str(body, "destinationName"), 200);
        int routeMode = ApiValues.integer(body, "routeMode", 2);
        if (routeMode < 0 || routeMode > 2) routeMode = 2;   // 0 안전 우선 / 1 최단 / 2 자전거도로
        boolean arrived = ApiValues.bool(body, "arrived");
        int hazards = Math.max(0, ApiValues.integer(body, "hazardZonesPassed", 0));
        String id = UUID.randomUUID().toString();

        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(
                     "INSERT INTO ride_record(id, kakao_id, started_at, ended_at, distance_m, duration_s, "
                             + "origin_name, destination_name, route_mode, arrived, hazard_zones_passed) "
                             + "VALUES(?, ?, ?, ?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, id);
            ps.setLong(2, kakaoId);
            ps.setLong(3, startedAt);
            ps.setLong(4, endedAt);
            ps.setInt(5, distance);
            ps.setInt(6, duration);
            ps.setString(7, origin);
            ps.setString(8, destination);
            ps.setInt(9, routeMode);
            ps.setBoolean(10, arrived);
            ps.setInt(11, hazards);
            ps.executeUpdate();
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("startedAt", startedAt);
        item.put("endedAt", endedAt);
        item.put("distanceMeters", distance);
        item.put("durationSeconds", duration);
        item.put("originName", origin);
        item.put("destinationName", destination);
        item.put("routeMode", routeMode);
        item.put("arrived", arrived);
        item.put("hazardZonesPassed", hazards);
        return ApiValues.okItem(item);
    }

    /** DB 한 줄 → 앱 JSON 이름 */
    private static Map<String, Object> row(ResultSet rs) throws SQLException {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", rs.getString("id"));
        o.put("startedAt", rs.getLong("started_at"));
        o.put("endedAt", rs.getLong("ended_at"));
        o.put("distanceMeters", rs.getInt("distance_m"));
        o.put("durationSeconds", rs.getInt("duration_s"));
        o.put("originName", rs.getString("origin_name"));
        o.put("destinationName", rs.getString("destination_name"));
        o.put("routeMode", rs.getInt("route_mode"));
        o.put("arrived", rs.getBoolean("arrived"));
        o.put("hazardZonesPassed", rs.getInt("hazard_zones_passed"));
        return o;
    }
}
