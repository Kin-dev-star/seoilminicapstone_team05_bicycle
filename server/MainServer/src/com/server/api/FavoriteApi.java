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
 * 즐겨찾기 API (2026-12-12 통합: 이준민 12/09 server2 의 favorites() 설계를 바탕으로 윤현호가 AI(Claude)를 활용해 작성).
 *
 *  GET    /api/favorites              로그인 필요, 내 즐겨찾기 (집 → 회사 → 나머지)  → {"ok":true,"items":[...]}
 *  POST   /api/favorites              로그인 필요, id "" 면 추가 / 있으면 수정        → {"ok":true,"item":{...}}
 *  DELETE /api/favorites?id=즐겨찾기id  로그인 필요, 내 것만 삭제                     → {"ok":true}
 *
 *  - HOME / WORK 는 사용자당 하나: 새로 저장하면 기존 집(회사)을 덮어씀
 *  - 수정·삭제는 본인 것만 (WHERE id = ? AND kakao_id = ?). 남의 id 면 404
 *  - JSON 이름은 앱 JsonCodec.favorite 와 같음: id, type, label, placeName, address, latitude, longitude
 */
public final class FavoriteApi {
    private FavoriteApi() {}

    private static final String SELECT =
            "SELECT id, type, label, place_name, address, latitude, longitude FROM favorite_place ";

    public static ApiResponse handle(Context context, ApiRequest request) throws Exception {
        if (!request.path.equals("/api/favorites")) return ApiResponse.error(404, "없는 API입니다: " + request.path);
        if (request.method.equals("GET")) return list(context, request);
        if (request.method.equals("POST")) return save(context, request);
        if (request.method.equals("DELETE")) return delete(context, request);
        return ApiResponse.error(405, "지원하지 않는 요청 방식입니다.");
    }

    /** GET /api/favorites */
    private static ApiResponse list(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);
        List<Object> items = new ArrayList<>();
        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement(SELECT
                     + "WHERE kakao_id = ? ORDER BY FIELD(type, 'HOME', 'WORK', 'OTHER'), label, place_name")) {
            ps.setLong(1, kakaoId);
            try (ResultSet rs = ps.executeQuery()) {
                while (rs.next()) items.add(row(rs));
            }
        }
        Map<String, Object> out = ApiValues.ok();
        out.put("items", items);
        return ApiResponse.json(200, out);
    }

    /** POST /api/favorites  본문: {"id":"","type":"HOME","label":"집","placeName":"...","address":"...","latitude":..,"longitude":..} */
    private static ApiResponse save(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);
        Map<String, Object> body = ApiValues.body(request);

        String type = ApiValues.trim(MiniJson.str(body, "type")).toUpperCase();
        if (!type.equals("HOME") && !type.equals("WORK") && !type.equals("OTHER")) type = "OTHER";
        String label = ApiValues.cut(MiniJson.str(body, "label"), 50);
        String placeName = ApiValues.cut(MiniJson.str(body, "placeName"), 200);
        String address = ApiValues.cut(MiniJson.str(body, "address"), 300);
        Double lat = ApiValues.dbl(body, "latitude");
        Double lng = ApiValues.dbl(body, "longitude");
        if (lat == null || lng == null || (lat == 0 && lng == 0)) return ApiResponse.error(400, "장소 위치가 없습니다.");
        if (placeName.isEmpty() && address.isEmpty()) return ApiResponse.error(400, "장소 이름을 입력해 주세요.");
        String id = ApiValues.trim(MiniJson.str(body, "id"));

        try (Connection c = context.sqlConnector_CreateConnection(0)) {
            boolean auto = c.getAutoCommit();
            c.setAutoCommit(false);
            try {
                if (id.isEmpty()) {
                    // 집·회사는 하나만: 이미 있으면 그 줄을 고침 (id 유지)
                    if (!type.equals("OTHER")) id = findIdByType(c, kakaoId, type);
                    if (id.isEmpty()) {
                        id = UUID.randomUUID().toString();
                        insert(c, id, kakaoId, type, label, placeName, address, lat, lng);
                    } else {
                        update(c, id, kakaoId, type, label, placeName, address, lat, lng);
                    }
                } else if (update(c, id, kakaoId, type, label, placeName, address, lat, lng) == 0) {
                    c.rollback();
                    return ApiResponse.error(404, "즐겨찾기를 찾을 수 없습니다.");   // 없는 id 또는 남의 것
                }
                if (!type.equals("OTHER")) {
                    // 다른 줄을 집·회사로 바꾼 경우 예전 집·회사는 지움
                    try (PreparedStatement ps = c.prepareStatement(
                            "DELETE FROM favorite_place WHERE kakao_id = ? AND type = ? AND id <> ?")) {
                        ps.setLong(1, kakaoId);
                        ps.setString(2, type);
                        ps.setString(3, id);
                        ps.executeUpdate();
                    }
                }
                c.commit();
            } catch (SQLException e) {
                c.rollback();
                throw e;
            } finally {
                c.setAutoCommit(auto);
            }
        }

        Map<String, Object> item = new LinkedHashMap<>();
        item.put("id", id);
        item.put("type", type);
        item.put("label", label);
        item.put("placeName", placeName);
        item.put("address", address);
        item.put("latitude", lat);
        item.put("longitude", lng);
        return ApiValues.okItem(item);
    }

    /** DELETE /api/favorites?id=즐겨찾기id */
    private static ApiResponse delete(Context context, ApiRequest request) throws Exception {
        long kakaoId = ApiRouter.auth().requireUser(request);
        String id = request.query.getOrDefault("id", "").trim();
        if (id.isEmpty()) return ApiResponse.error(400, "삭제할 즐겨찾기 id가 없습니다.");
        try (Connection c = context.sqlConnector_CreateConnection(0);
             PreparedStatement ps = c.prepareStatement("DELETE FROM favorite_place WHERE id = ? AND kakao_id = ?")) {
            ps.setString(1, id);
            ps.setLong(2, kakaoId);
            if (ps.executeUpdate() == 0) return ApiResponse.error(404, "즐겨찾기를 찾을 수 없습니다.");
        }
        return ApiResponse.json(200, ApiValues.ok());
    }

    // ───────── DB 도우미 ─────────

    private static String findIdByType(Connection c, long kakaoId, String type) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "SELECT id FROM favorite_place WHERE kakao_id = ? AND type = ? LIMIT 1")) {
            ps.setLong(1, kakaoId);
            ps.setString(2, type);
            try (ResultSet rs = ps.executeQuery()) {
                return rs.next() ? rs.getString("id") : "";
            }
        }
    }

    private static void insert(Connection c, String id, long kakaoId, String type, String label, String placeName,
                               String address, double lat, double lng) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "INSERT INTO favorite_place(id, kakao_id, type, label, place_name, address, latitude, longitude) "
                        + "VALUES(?, ?, ?, ?, ?, ?, ?, ?)")) {
            ps.setString(1, id);
            ps.setLong(2, kakaoId);
            ps.setString(3, type);
            ps.setString(4, label);
            ps.setString(5, placeName);
            ps.setString(6, address);
            ps.setDouble(7, lat);
            ps.setDouble(8, lng);
            ps.executeUpdate();
        }
    }

    /** 본인 줄만 고침. 고친 줄 수를 돌려줌 (0 = 없거나 남의 것) */
    private static int update(Connection c, String id, long kakaoId, String type, String label, String placeName,
                              String address, double lat, double lng) throws SQLException {
        try (PreparedStatement ps = c.prepareStatement(
                "UPDATE favorite_place SET type = ?, label = ?, place_name = ?, address = ?, latitude = ?, longitude = ? "
                        + "WHERE id = ? AND kakao_id = ?")) {
            ps.setString(1, type);
            ps.setString(2, label);
            ps.setString(3, placeName);
            ps.setString(4, address);
            ps.setDouble(5, lat);
            ps.setDouble(6, lng);
            ps.setString(7, id);
            ps.setLong(8, kakaoId);
            return ps.executeUpdate();
        }
    }

    private static Map<String, Object> row(ResultSet rs) throws SQLException {
        Map<String, Object> o = new LinkedHashMap<>();
        o.put("id", rs.getString("id"));
        o.put("type", rs.getString("type"));
        o.put("label", rs.getString("label"));
        o.put("placeName", rs.getString("place_name"));
        o.put("address", rs.getString("address"));
        o.put("latitude", rs.getDouble("latitude"));
        o.put("longitude", rs.getDouble("longitude"));
        return o;
    }
}
