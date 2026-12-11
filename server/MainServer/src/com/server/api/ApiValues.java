package com.server.api;

import java.util.LinkedHashMap;
import java.util.Map;

/** 제보·주행기록·즐겨찾기 API가 같이 쓰는 도우미 (2026-12-12) */
final class ApiValues {
    private ApiValues() {}

    static Map<String, Object> ok() {
        Map<String, Object> out = new LinkedHashMap<>();
        out.put("ok", true);
        return out;
    }

    static ApiResponse okItem(Map<String, Object> item) {
        Map<String, Object> out = ok();
        out.put("item", item);
        return ApiResponse.json(200, out);
    }

    /** 요청 본문 JSON → Map (빈 본문은 {}) */
    static Map<String, Object> body(ApiRequest request) {
        return MiniJson.parseObject(request.body == null || request.body.isBlank() ? "{}" : request.body);
    }

    /** JSON 숫자는 MiniJson 이 Long 또는 Double 로 줌 → 둘 다 받기. 없거나 숫자가 아니면 null */
    static Double dbl(Map<String, Object> m, String key) {
        Object v = m.get(key);
        return v instanceof Number ? ((Number) v).doubleValue() : null;
    }

    static long lng(Map<String, Object> m, String key, long fallback) {
        Object v = m.get(key);
        return v instanceof Number ? ((Number) v).longValue() : fallback;
    }

    static int integer(Map<String, Object> m, String key, int fallback) {
        Object v = m.get(key);
        return v instanceof Number ? ((Number) v).intValue() : fallback;
    }

    static boolean bool(Map<String, Object> m, String key) {
        return Boolean.TRUE.equals(m.get(key));
    }

    static String trim(String s) {
        return s == null ? "" : s.trim();
    }

    /** DB 열 길이를 넘지 않게 자름 (VARCHAR 초과 오류 방지) */
    static String cut(String s, int max) {
        String t = trim(s);
        return t.length() <= max ? t : t.substring(0, max);
    }

    static int parseInt(String s, int fallback) {
        try { return s == null ? fallback : Integer.parseInt(s.trim()); }
        catch (NumberFormatException e) { return fallback; }
    }
}
