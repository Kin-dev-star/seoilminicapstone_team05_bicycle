# -*- coding: utf-8 -*-
"""2026-12-06 B: 경로 이탈 재탐색 보강 정적 검사."""
from pathlib import Path

root = Path(__file__).parents[1]
java = root / 'app/src/main/java/com/example/bicyclesafety'
ui = root / 'app/src/main/java/com/example/app/ui'
policy = (java / 'ReroutePolicy.java').read_text(encoding='utf-8')
planner = (java / 'SafetyRoutePlanner.java').read_text(encoding='utf-8')
main = (java / 'MainActivity.java').read_text(encoding='utf-8')
nav = (ui / 'main/NavigationScreen.kt').read_text(encoding='utf-8')
bridge = (ui / 'BikeUiBridge.kt').read_text(encoding='utf-8')

checks = {
    '시간 제한 상수(8초)·주행 중 후보 3개': 'SAFE_REROUTE_BUDGET_MS = 8_000' in policy and 'RIDING_MAX_CANDIDATES = 3' in policy,
    '반복 제한(2분 3번)·연속 실패 1분 쉼': 'MAX_AUTO_IN_WINDOW = 3' in policy and 'WINDOW_MS = 120_000' in policy
        and 'MAX_CONSECUTIVE_FAILURES = 2' in policy and 'FAILURE_BACKOFF_MS = 60_000' in policy,
    '자동 재탐색이 규칙을 따름': 'reroutePolicy.canAutoReroute(now)' in main and 'reroutePolicy.onStarted(startedAt, automatic)' in main,
    '실패 시 자전거 기본 경로로 대체': 'found = bike != null ? bike : shortest;' in main and 'fellBack = true;' in main,
    '주행 중 후보·시간 줄인 안전 재탐색': 'ReroutePolicy.RIDING_MAX_CANDIDATES' in main and 'int maxCandidates, long timeoutSeconds' in planner,
    '경로로 돌아오면 기존 경로 유지': 'ReroutePolicy.keepExistingRoute(automatic, lastOffRouteMeters, OFF_ROUTE_METERS)' in main,
    '새 경로 음성 안내(설정 따름)': 'speakQueued("새 경로로 안내합니다.");' in main,
    '실패해도 기존 경로 계속 안내': '기존 경로로 계속 안내합니다' in main and 'reroutePolicy.onFailed(' in main,
    '재탐색 후 위험 구간 누적 유지': 'rideZonesPassedBase += hazardAhead.passedCount();' in main,
    '이탈 시뮬레이션(디버그 전용)': 'public void onSimulateDetourRequested()' in main and 'if (!BuildConfig.DEBUG) return;' in main
        and 'onSimulateDetour' in nav and 'activity.onSimulateDetourRequested()' in bridge,
    '재탐색 후 시뮬레이션 새 경로 따라감': 'restartSimulationFeed(result.points)' in main,
}
for name, passed in checks.items():
    assert passed, 'FAIL: ' + name
    print('PASS:', name)
print('PASS: 재탐색 정적 검사 %d개' % len(checks))
