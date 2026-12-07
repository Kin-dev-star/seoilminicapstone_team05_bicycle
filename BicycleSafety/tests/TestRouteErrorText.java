package com.example.bicyclesafety;

import java.io.IOException;
import java.net.SocketTimeoutException;
import java.net.UnknownHostException;

/** 경로 조회 실패 문구(RouteErrorText) 테스트. Android·네트워크 없이 실행. */
public final class TestRouteErrorText {
    private static int checked = 0;
    private static void expect(boolean value, String description) {
        checked++;
        if (!value) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        // 1) 2026-12-06 비행기 모드에서 실제로 화면에 나온 문장 → 인터넷 안내
        String airplane = RouteErrorText.BOTH_FAILED_PREFIX
                + "Unable to resolve host \"dapi.kakao.com\": No address associated with hostname / "
                + "Unable to resolve host \"dapi.kakao.com\": No address associated with hostname";
        expect(RouteErrorText.forUser(new IllegalStateException(airplane)).equals(RouteErrorText.NETWORK),
                "비행기 모드 문장은 인터넷 안내로");

        // 2) 원인 예외로 판단: 주소 못 찾음, 시간 초과
        expect(RouteErrorText.forUser(new IOException("장소 검색 실패", new UnknownHostException("x")))
                .equals(RouteErrorText.NETWORK), "원인이 UnknownHost 면 인터넷 안내");
        expect(RouteErrorText.forUser(new SocketTimeoutException("connect timed out"))
                .equals(RouteErrorText.NETWORK), "시간 초과도 인터넷 안내");
        expect(RouteErrorText.fromMessage("failed to connect to dapi.kakao.com/1.2.3.4 (port 443)")
                .equals(RouteErrorText.NETWORK), "연결 실패 문장");

        // 3) 우리 한국어 안내는 그대로
        String same = "출발지와 도착지가 동일합니다.";
        expect(RouteErrorText.forUser(new IllegalArgumentException(same)).equals(same), "같은 장소 안내 유지");
        String noResult = "'강남역' 검색 결과가 없습니다. 정확한 장소명을 입력해 주세요.";
        expect(RouteErrorText.forUser(new IOException(noResult)).equals(noResult), "검색 결과 없음 안내 유지");

        // 4) 두 경로 실패 머리말 뒤의 한국어 이유는 살림
        String notFound = "경로를 찾지 못했습니다. 장소나 이동 범위를 확인하세요.";
        expect(RouteErrorText.fromMessage(RouteErrorText.BOTH_FAILED_PREFIX + notFound + " / " + notFound)
                .equals(notFound), "두 경로 실패 시 첫 번째 한국어 이유 표시");

        // 5) 카카오 HTTP 오류(뒤에 영어 설명)와 영어만 있는 문장은 일반 안내
        expect(RouteErrorText.fromMessage("카카오 API 응답 오류 (HTTP 500): internal error")
                .equals(RouteErrorText.GENERIC), "카카오 HTTP 오류는 일반 안내");
        expect(RouteErrorText.fromMessage("Value <html> of type java.lang.String cannot be converted")
                .equals(RouteErrorText.GENERIC), "영어만 있는 문장은 일반 안내");

        // 6) 빈 값
        expect(RouteErrorText.forUser(null).equals(RouteErrorText.GENERIC), "null 은 일반 안내");
        expect(RouteErrorText.forUser(new RuntimeException()).equals(RouteErrorText.GENERIC), "메시지 없음은 일반 안내");

        System.out.println("PASS: " + checked + " route error text checks");
    }
}
