package com.example.bicyclesafety;

/** Android 없이 실행하는 재탐색 규칙(ReroutePolicy) 테스트. */
public final class TestReroutePolicy {
    private static int checked = 0;
    private static void expect(boolean value, String description) {
        checked++;
        if (!value) throw new AssertionError(description);
    }

    public static void main(String[] args) {
        ReroutePolicy p = new ReroutePolicy();
        long t = 1_000_000;

        // 1) 처음에는 바로 가능, 시작 후 15초 동안은 불가
        expect(p.canAutoReroute(t), "처음에는 자동 재탐색 가능");
        p.onStarted(t, true); p.onSucceeded();
        expect(!p.canAutoReroute(t + 10_000), "15초 안에는 다시 안 함");
        expect(!p.canAutoReroute(t + 15_000), "정확히 15초도 아직 안 함 (기존 > 15000 과 같음)");
        expect(p.canAutoReroute(t + 15_001), "15초 지나면 가능");
        expect(!p.isPaused(t + 10_000), "간격 대기는 '멈춤' 아님");

        // 2) 2분 안에 자동 3번이면 멈춤, 첫 번째가 2분 지나면 다시 가능
        p.onStarted(t + 20_000, true); p.onSucceeded();
        p.onStarted(t + 40_000, true); p.onSucceeded();
        expect(!p.canAutoReroute(t + 60_000), "2분 안에 3번 → 멈춤");
        expect(p.isPaused(t + 60_000), "멈춤 상태 표시");
        expect(p.canAutoReroute(t + 120_000), "첫 재탐색 후 2분 지나면 다시 가능");
        expect(!p.isPaused(t + 120_000), "멈춤 풀림");

        // 3) 수동 재탐색은 반복 횟수에 들어가지 않음
        ReroutePolicy m = new ReroutePolicy();
        m.onStarted(t, false); m.onStarted(t + 20_000, false); m.onStarted(t + 40_000, false);
        expect(m.canAutoReroute(t + 60_000), "수동 3번은 자동 제한에 안 들어감");

        // 4) 연속 2번 실패 → 1분 쉼, 성공하면 초기화
        ReroutePolicy f = new ReroutePolicy();
        f.onStarted(t, true); f.onFailed(t + 1_000);
        expect(f.canAutoReroute(t + 16_000), "1번 실패는 15초 뒤 다시 시도");
        f.onStarted(t + 16_000, true); f.onFailed(t + 17_000);
        expect(f.consecutiveFailures() == 2, "연속 실패 2번");
        expect(!f.canAutoReroute(t + 40_000), "연속 2번 실패 → 1분 쉼");
        expect(f.isPaused(t + 40_000), "실패로 멈춤 표시");
        expect(f.canAutoReroute(t + 17_000 + 60_000), "1분 지나면 다시 시도");
        f.onStarted(t + 80_000, false); f.onSucceeded();
        expect(f.consecutiveFailures() == 0, "성공하면 실패 횟수 초기화");

        // 5) reset: 안내 새로 시작하면 모두 초기화
        p.onStarted(t + 130_000, true); p.onStarted(t + 150_000, true);
        p.reset();
        expect(p.canAutoReroute(t + 151_000), "reset 후 바로 가능");

        // 6) 원래 경로로 돌아왔으면 기존 경로 유지 (자동일 때만)
        expect(ReroutePolicy.keepExistingRoute(true, 10, 40), "자동 + 경로 위(10m) → 유지");
        expect(ReroutePolicy.keepExistingRoute(true, 40, 40), "자동 + 딱 40m → 유지 (이탈 기준은 40m 초과)");
        expect(!ReroutePolicy.keepExistingRoute(true, 80, 40), "자동 + 아직 벗어남 → 바꿈");
        expect(!ReroutePolicy.keepExistingRoute(false, 10, 40), "수동 재탐색은 항상 바꿈");
        expect(!ReroutePolicy.keepExistingRoute(true, Double.NaN, 40), "위치 모르면 바꿈");

        // 7) 시간 제한 계산과 상수
        expect(ReroutePolicy.remainingSeconds(t + 8_000, t) == 8, "8초 남음");
        expect(ReroutePolicy.remainingSeconds(t + 500, t) == 1, "최소 1초");
        expect(ReroutePolicy.SAFE_REROUTE_BUDGET_MS == 8_000, "안전 재탐색 8초 제한");
        expect(ReroutePolicy.RIDING_MAX_CANDIDATES == 3, "주행 중 후보 3개");
        expect(ReroutePolicy.RIDING_MAX_CANDIDATES < SafetyRoutePlanner.MAX_CANDIDATES, "처음 탐색(10개)보다 적음");

        // 8) 이탈 시뮬레이션 거리 모양: 14m씩 84m까지 → 유지 → 돌아옴 → 0
        expect(MainActivityDetour.offset(0) == 14.0 && MainActivityDetour.offset(5) == 84.0, "벗어나기 14→84m");
        expect(MainActivityDetour.offset(10) == 84.0, "84m 유지");
        expect(MainActivityDetour.offset(19) == 14.0 && MainActivityDetour.offset(20) == 0.0, "돌아오기 → 0");
        int offTicks = 0;
        for (int i = 0; i < 20; i++) if (MainActivityDetour.offset(i) > 40) offTicks++;
        expect(offTicks >= 6, "40m 넘게 벗어난 틱이 3번 연속 조건보다 충분히 김, 실제 " + offTicks);

        System.out.println("PASS: " + checked + " reroute policy checks");
    }

    /** MainActivity.detourOffsetMeters 와 같은 식 (MainActivity 는 안드로이드 없이 못 불러서 식만 복사해 확인) */
    private static final class MainActivityDetour {
        static double offset(int tick) {
            if (tick < 0 || tick >= 20) return 0;
            if (tick < 6) return (tick + 1) * 14.0;
            if (tick < 14) return 84.0;
            return (20 - tick) * 14.0;
        }
    }
}
