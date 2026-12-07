package com.example.bicyclesafety;

import java.io.InterruptedIOException;
import java.net.ConnectException;
import java.net.UnknownHostException;
import java.util.Locale;

/**
 * 경로 조회 실패를 화면에 보여 줄 한국어 문구로 바꿉니다 (2026-12-07).
 * 인터넷 끊김·시간 초과 같은 영어 오류는 화면에 그대로 보이지 않게 하고, 원래 오류는 호출한 쪽에서 로그로 남깁니다.
 * 우리 코드가 만든 한국어 안내("검색 결과가 없습니다" 등)는 그대로 보여 줍니다.
 */
public final class RouteErrorText {
    private RouteErrorText() {}

    static final String NETWORK = "인터넷에 연결할 수 없어 경로를 찾지 못했어요. 연결을 확인하고 다시 시도해 주세요.";
    static final String GENERIC = "경로를 찾지 못했어요. 잠시 후 다시 시도해 주세요.";
    /** MainActivity 가 두 경로 모두 실패했을 때 붙이는 머리말 (뒤에 "자전거 오류 / 최단 오류") */
    static final String BOTH_FAILED_PREFIX = "자전거 경로 조회 실패: ";
    /** KakaoRouteRepository 가 HTTP 오류 때 붙이는 머리말 (뒤에 영어 설명이 올 수 있음) */
    private static final String KAKAO_HTTP_PREFIX = "카카오 API 응답 오류";
    /** 안드로이드·자바 네트워크 오류 문장에 들어가는 표현 (원인 예외가 사라진 경우 대비) */
    private static final String[] NETWORK_MARKERS = {
            "unable to resolve host", "failed to connect", "timed out", "timeout",
            "network is unreachable", "connection reset", "connection refused", "no address associated"};

    public static String forUser(Throwable error) {
        if (error == null) return GENERIC;
        for (Throwable t = error; t != null; t = t.getCause()) {
            if (t instanceof UnknownHostException || t instanceof ConnectException
                    || t instanceof InterruptedIOException) return NETWORK;
        }
        return fromMessage(error.getMessage());
    }

    static String fromMessage(String message) {
        if (message == null || message.trim().isEmpty()) return GENERIC;
        String lower = message.toLowerCase(Locale.ROOT);
        for (String marker : NETWORK_MARKERS) {
            if (lower.contains(marker)) return NETWORK;
        }
        if (message.startsWith(BOTH_FAILED_PREFIX)) {
            // 두 경로의 오류 중 첫 번째만 보고 판단 (보통 둘이 같은 이유)
            String first = message.substring(BOTH_FAILED_PREFIX.length()).split(" / ", 2)[0];
            return fromMessage(first);
        }
        if (message.startsWith(KAKAO_HTTP_PREFIX)) return GENERIC;
        return hasHangul(message) ? message : GENERIC;
    }

    private static boolean hasHangul(String text) {
        for (int i = 0; i < text.length(); i++) {
            char c = text.charAt(i);
            if (c >= '가' && c <= '힣') return true;
        }
        return false;
    }
}
