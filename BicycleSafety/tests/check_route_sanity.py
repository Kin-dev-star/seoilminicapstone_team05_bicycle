# -*- coding: utf-8 -*-
"""2026-12-06 A: 안전 우회 경로 '이어 붙인 결과' 점검(RouteSanity) 연결 정적 검사."""
from pathlib import Path

root = Path(__file__).parents[1]
java = root / 'app/src/main/java/com/example/bicyclesafety'
sanity = (java / 'RouteSanity.java').read_text(encoding='utf-8')
planner = (java / 'SafetyRoutePlanner.java').read_text(encoding='utf-8')
activity = (java / 'MainActivity.java').read_text(encoding='utf-8')
test = (root / 'tests/TestRouteSanity.java').read_text(encoding='utf-8')

checks = {
    '점검 항목 5가지': all(k in sanity for k in ('BACKTRACK', 'VIA_FAR', 'SEAM_GAP', 'UTURN', 'LOOP')),
    '기준값(150m/20m/50m/30m)': 'BACKTRACK_WINDOW_METERS = 150' in sanity and 'BACKTRACK_MEAN_METERS = 20' in sanity
        and 'VIA_SNAP_MAX_METERS = 50' in sanity and 'SEAM_GAP_MAX_METERS = 30' in sanity,
    '지금은 진단만(ENFORCE=false)': 'static final boolean ENFORCE = false;' in sanity,
    '우회 경로마다 점검 호출': 'RouteSanity.check(first.points, second.points, via.latitude, via.longitude, allSteps)' in planner,
    'ENFORCE 켜면 거르기': 'if (RouteSanity.ENFORCE && !flags.isEmpty())' in planner,
    '기존 찍고 오는 경로 검사 유지': 'isOutAndBack(first.points, second.points)' in planner,
    '거른 이유별 개수': 'rejectReasons' in planner and 'sanityFlags' in planner and 'REJECT_TIMEOUT' in planner,
    '진단 로그(첫 탐색·재탐색)': activity.count('.diagnosticSummary()') >= 2,
    '카카오 응답 항목 이름 로그(값 없음)': 'lastResponseKeys = keys.toString();' in (java / 'KakaoRouteRepository.java').read_text(encoding='utf-8')
        and 'KakaoRouteRepository.lastResponseKeys' in activity,
    '단위 테스트(직선·되돌아가기·이음매·고리)': all(k in test for k in ('직선 경로', '되돌아가기', '이음매', '고리')),
}
for name, passed in checks.items():
    assert passed, 'FAIL: ' + name
    print('PASS:', name)
print('PASS: RouteSanity 정적 검사 %d개' % len(checks))
