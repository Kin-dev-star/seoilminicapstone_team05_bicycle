package com.example.bicyclesafety;

import java.util.ArrayDeque;

/**
 * 주행 중 경로 재탐색 규칙 (2026-12-06 B). 안드로이드 의존성 없음 → tests/TestReroutePolicy.java.
 *
 * - 자동 재탐색은 15초 간격 (기존과 같음)
 * - GPS가 튀는 곳(고가 아래·터널)에서 반복되지 않게: 2분 안에 자동 재탐색 3번이면 잠시 멈춤
 * - 연속 2번 실패하면(네트워크 끊김 등) 1분 동안 자동 재탐색 쉼
 * - 수동 재탐색 버튼은 위 제한과 상관없이 동작 (이미 찾는 중일 때만 막음)
 * - 안전 우선 재탐색은 주행 중이므로 후보 3개, 전체 8초 안에 끝내고 못 하면 자전거 기본 경로로 안내
 */
public final class ReroutePolicy {
    /** 자동 재탐색 최소 간격 (기존 값 유지) */
    public static final long MIN_INTERVAL_MS = 15_000;
    /** 이 시간 안에 */
    public static final long WINDOW_MS = 120_000;
    /** 자동 재탐색을 이 횟수까지만 */
    public static final int MAX_AUTO_IN_WINDOW = 3;
    /** 연속 실패가 이 횟수면 */
    public static final int MAX_CONSECUTIVE_FAILURES = 2;
    /** 이 시간 동안 자동 재탐색 쉼 */
    public static final long FAILURE_BACKOFF_MS = 60_000;
    /** 안전 우선 재탐색 전체 시간 제한. 넘으면 자전거 기본 경로로 안내 */
    public static final long SAFE_REROUTE_BUDGET_MS = 8_000;
    /** 주행 중 안전 우선 재탐색 후보 수 (처음 경로 찾기는 10개) */
    public static final int RIDING_MAX_CANDIDATES = 3;

    private final ArrayDeque<Long> autoTimes = new ArrayDeque<>();
    private long lastAttemptAt = Long.MIN_VALUE / 2;
    private long lastFailureAt = Long.MIN_VALUE / 2;
    private int consecutiveFailures = 0;

    /** 안내를 새로 시작할 때 */
    public void reset() {
        autoTimes.clear();
        lastAttemptAt = Long.MIN_VALUE / 2;
        lastFailureAt = Long.MIN_VALUE / 2;
        consecutiveFailures = 0;
    }

    /** 자동 재탐색을 해도 되는지 (now = 기기 부팅 후 ms) */
    public boolean canAutoReroute(long now) {
        if (now - lastAttemptAt <= MIN_INTERVAL_MS) return false;
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES && now - lastFailureAt < FAILURE_BACKOFF_MS) return false;
        prune(now);
        return autoTimes.size() < MAX_AUTO_IN_WINDOW;
    }

    /** 반복 제한 때문에 멈춘 상태인지 (간격 15초 대기는 제외) — 화면 안내용 */
    public boolean isPaused(long now) {
        if (consecutiveFailures >= MAX_CONSECUTIVE_FAILURES && now - lastFailureAt < FAILURE_BACKOFF_MS) return true;
        prune(now);
        return autoTimes.size() >= MAX_AUTO_IN_WINDOW;
    }

    public void onStarted(long now, boolean automatic) {
        lastAttemptAt = now;
        if (automatic) autoTimes.addLast(now);
    }

    public void onSucceeded() { consecutiveFailures = 0; }

    public void onFailed(long now) {
        consecutiveFailures++;
        lastFailureAt = now;
    }

    public int consecutiveFailures() { return consecutiveFailures; }

    private void prune(long now) {
        while (!autoTimes.isEmpty() && now - autoTimes.peekFirst() >= WINDOW_MS) autoTimes.pollFirst();
    }

    /**
     * 재탐색 결과가 왔을 때 기존 경로를 그대로 둘지.
     * 자동 재탐색인데 그사이 사용자가 원래 경로로 돌아왔으면(지금 이탈 거리가 기준 이하) 바꾸지 않음.
     * 수동 재탐색은 사용자가 원한 것이므로 항상 바꿈. 위치를 모르면(NaN) 바꿈.
     */
    public static boolean keepExistingRoute(boolean automatic, double currentOffRouteMeters, double offRouteThreshold) {
        if (!automatic || Double.isNaN(currentOffRouteMeters)) return false;
        return currentOffRouteMeters <= offRouteThreshold;
    }

    /** 남은 시간(ms)을 후보 조회 시간 제한(초, 최소 1초)으로 */
    public static long remainingSeconds(long deadline, long now) {
        return Math.max(1, (deadline - now) / 1000);
    }
}
