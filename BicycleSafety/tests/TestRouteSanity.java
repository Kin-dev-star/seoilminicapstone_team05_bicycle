package com.example.bicyclesafety;

import java.util.ArrayList;
import java.util.Arrays;
import java.util.List;

/** Android·네트워크 없이 실행하는 이어 붙인 우회 경로 점검(RouteSanity) 테스트. */
public final class TestRouteSanity {
    private static int checked = 0;
    private static void expect(boolean value, String description) {
        checked++;
        if (!value) throw new AssertionError(description);
    }

    private static final double LAT0 = 37.5, LNG0 = 127.0;
    private static final double M_LAT = 1.0 / 111320.0;
    private static final double M_LNG = 1.0 / (111320.0 * Math.cos(Math.toRadians(LAT0)));

    /** 기준점에서 (북쪽 m, 동쪽 m) 위치 */
    private static KakaoRouteRepository.Point at(double northM, double eastM) {
        return new KakaoRouteRepository.Point(LAT0 + northM * M_LAT, LNG0 + eastM * M_LNG);
    }

    /** (n1,e1) → (n2,e2) 를 10m 간격 점으로 (끝점 포함) */
    private static List<KakaoRouteRepository.Point> line(double n1, double e1, double n2, double e2) {
        List<KakaoRouteRepository.Point> out = new ArrayList<>();
        double len = Math.hypot(n2 - n1, e2 - e1);
        int steps = Math.max(1, (int) Math.round(len / 10));
        for (int i = 0; i <= steps; i++) {
            double t = (double) i / steps;
            out.add(at(n1 + (n2 - n1) * t, e1 + (e2 - e1) * t));
        }
        return out;
    }

    /** 여러 꼭짓점을 잇는 경로 (꼭짓점 중복 제거) */
    private static List<KakaoRouteRepository.Point> path(double[]... corners) {
        List<KakaoRouteRepository.Point> out = new ArrayList<>();
        for (int i = 1; i < corners.length; i++) {
            List<KakaoRouteRepository.Point> seg = line(corners[i - 1][0], corners[i - 1][1], corners[i][0], corners[i][1]);
            out.addAll(i == 1 ? seg : seg.subList(1, seg.size()));
        }
        return out;
    }

    private static double[] c(double n, double e) { return new double[]{n, e}; }

    private static List<String> check(List<KakaoRouteRepository.Point> first, List<KakaoRouteRepository.Point> second,
                                      KakaoRouteRepository.Point via, List<KakaoRouteRepository.GuideStep> steps) {
        return RouteSanity.check(first, second, via.latitude, via.longitude, steps);
    }

    public static void main(String[] args) {
        // 1) 곧게 이어지는 정상 경로: 북쪽 500m → 계속 북쪽 500m
        List<KakaoRouteRepository.Point> first = path(c(0, 0), c(500, 0));
        List<KakaoRouteRepository.Point> second = path(c(500, 0), c(1000, 0));
        List<String> ok = check(first, second, at(500, 0), null);
        expect(ok.isEmpty(), "직선 경로는 문제 없음, 실제 " + ok);

        // 2) 꺾여서 이어지는 정상 경로: 북쪽 500m → 동쪽 500m
        List<String> turn = check(first, path(c(500, 0), c(500, 500)), at(500, 0), null);
        expect(turn.isEmpty(), "직각으로 꺾는 경로는 문제 없음, 실제 " + turn);

        // 3) 되돌아가기: 북쪽 500m 갔다가 남쪽으로 200m 되돌아온 뒤 동쪽
        List<KakaoRouteRepository.Point> back = path(c(500, 0), c(300, 0), c(300, 400));
        List<String> bt = check(first, back, at(500, 0), null);
        expect(bt.contains(RouteSanity.BACKTRACK), "200m 되돌아오면 되돌아가기, 실제 " + bt);
        expect(bt.contains(RouteSanity.LOOP), "같은 길을 두 번 지나면 고리로도 잡힘, 실제 " + bt);
        expect(RouteSanity.isBacktrack(first, back), "isBacktrack 직접 확인");
        // 기존 isOutAndBack(50~250m 전부 겹침)은 200m짜리 짧은 되돌아가기를 못 잡음 → 새 점검이 필요한 이유
        expect(!SafetyRoutePlanner.isOutAndBack(first, back), "기존 검사는 200m 되돌아가기를 놓침");

        // 4) 나란히 가는 길(25m 옆)로 되돌아오는 경우는 되돌아가기 아님 (평균 20m 초과)
        List<KakaoRouteRepository.Point> parallel = path(c(500, 25), c(300, 25), c(300, 400));
        expect(!RouteSanity.isBacktrack(first, parallel), "25m 옆 다른 길로 돌아오면 되돌아가기 아님");

        // 5) 우회지점이 길에서 멀리 떨어짐: 첫 구간 끝이 우회지점보다 80m 서쪽
        List<String> far = check(first, second, at(500, 80), null);
        expect(far.contains(RouteSanity.VIA_FAR), "우회지점 80m 떨어지면 걸림, 실제 " + far);
        List<String> near = check(first, second, at(500, 30), null);
        expect(!near.contains(RouteSanity.VIA_FAR), "우회지점 30m 이내면 통과");

        // 6) 이음매 끊김: 둘째 구간이 50m 동쪽에서 시작
        List<String> gap = check(first, path(c(500, 50), c(1000, 50)), at(500, 0), null);
        expect(gap.contains(RouteSanity.SEAM_GAP), "이음매 50m 끊기면 걸림, 실제 " + gap);
        List<String> smallGap = check(first, path(c(500, 10), c(1000, 10)), at(500, 0), null);
        expect(!smallGap.contains(RouteSanity.SEAM_GAP), "10m 간격은 통과");

        // 7) 유턴 안내: 이음매 근처(30m)만 문제, 먼 곳(400m)은 통과
        KakaoRouteRepository.Point nearSeam = at(470, 0), farAway = at(100, 0);
        List<String> ut = check(first, second, at(500, 0), Arrays.asList(
                new KakaoRouteRepository.GuideStep("유턴", nearSeam.latitude, nearSeam.longitude)));
        expect(ut.contains(RouteSanity.UTURN), "이음매 근처 유턴 안내는 걸림, 실제 " + ut);
        List<String> utFar = check(first, second, at(500, 0), Arrays.asList(
                new KakaoRouteRepository.GuideStep("유턴", farAway.latitude, farAway.longitude),
                new KakaoRouteRepository.GuideStep("우회전", nearSeam.latitude, nearSeam.longitude)));
        expect(!utFar.contains(RouteSanity.UTURN), "먼 유턴, 근처 우회전은 통과");

        // 8) 고리: 북 400 → 동 200 → (우회지점) → 남 200 → 서 400 으로 처음 길을 가로지름
        List<KakaoRouteRepository.Point> loopFirst = path(c(0, 0), c(400, 0), c(400, 200));
        List<KakaoRouteRepository.Point> loopSecond = path(c(400, 200), c(200, 200), c(200, -200));
        List<String> loop = check(loopFirst, loopSecond, at(400, 200), null);
        expect(loop.equals(Arrays.asList(RouteSanity.LOOP)), "가로지르는 경로는 고리만 걸림, 실제 " + loop);
        // ㄷ자로 돌아가지만 원래 길과 30m 이상 떨어지면 고리 아님
        List<KakaoRouteRepository.Point> uShape = path(c(0, 0), c(400, 0), c(400, 200), c(0, 200));
        expect(!RouteSanity.hasLoop(uShape), "200m 떨어진 ㄷ자 경로는 고리 아님");

        // 9) 짧은 구간(40m)은 되돌아가기 판단 안 함, 빈 입력은 문제 없음
        List<KakaoRouteRepository.Point> tiny = path(c(0, 0), c(40, 0));
        List<KakaoRouteRepository.Point> tinyBack = path(c(40, 0), c(0, 0));
        expect(!RouteSanity.isBacktrack(tiny, tinyBack), "50m 미만 구간은 판단 안 함");
        expect(RouteSanity.check(null, second, 0, 0, null).isEmpty(), "null 입력은 빈 목록");
        expect(RouteSanity.check(new ArrayList<>(), second, 0, 0, null).isEmpty(), "빈 경로는 빈 목록");

        // 10) 다시 찍기(샘플링): 100m 경로를 10m 간격 → 11점, 최대 50m → 6점
        List<KakaoRouteRepository.Point> hundred = path(c(0, 0), c(100, 0));
        expect(RouteSanity.sample(hundred, 10, Double.MAX_VALUE).size() == 11, "100m/10m = 11점");
        expect(RouteSanity.sample(hundred, 10, 50).size() == 6, "최대 50m면 6점");

        // 11) 기본값: 지금은 진단만 (거르지 않음)
        expect(!RouteSanity.ENFORCE, "ENFORCE 는 실제 경로 확인 전까지 false");

        // 12) 진단 요약 문자열
        SafetyRoutePlanner.Selection sel = new SafetyRoutePlanner.Selection(null, false, 0, 3.0, 3.0);
        java.util.Map<String, Integer> rejects = new java.util.LinkedHashMap<>();
        rejects.put(SafetyRoutePlanner.REJECT_TOO_LONG, 2);
        java.util.Map<String, Integer> flags = new java.util.LinkedHashMap<>();
        flags.put(RouteSanity.BACKTRACK, 1);
        sel.diagnostics(5, 3, rejects, flags);
        String summary = sel.diagnosticSummary();
        expect(summary.contains("거리 초과=2") && summary.contains("되돌아가기=1") && summary.contains("후보 5개"),
                "요약에 이유별 개수 표시, 실제 " + summary);

        // 13) 고른 경로 점검 결과와 검사 생략 이유 (2026-12-06 실기기 확인 후 추가)
        SafetyRoutePlanner.Selection picked = new SafetyRoutePlanner.Selection(null, true, 0, 3.0, 1.0);
        picked.chosenFlags = Arrays.asList(RouteSanity.LOOP);
        expect(picked.diagnosticSummary().contains("고른 경로 점검 [고리]"), "대안을 고르면 그 경로의 점검 결과 표시");
        SafetyRoutePlanner.Selection skipped = new SafetyRoutePlanner.Selection(null, false, 0, 0, 0);
        skipped.note = "기본 경로 주변 사고 이력 없음";
        expect(skipped.diagnosticSummary().endsWith("/ 기본 경로 주변 사고 이력 없음")
                && !skipped.diagnosticSummary().contains("고른 경로"), "검사 생략 이유 표시, 기본 경로면 고른 경로 표시 없음");

        System.out.println("PASS: " + checked + " route sanity checks");
    }
}
