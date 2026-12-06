# -*- coding: utf-8 -*-
"""12/02 요청 정적 검사 (빌드/실행 아님): 경로선 굵기·진한 테두리 + 안내 화살표 색상 설정."""
import re
from pathlib import Path
base = Path(__file__).resolve().parents[1]
java = base / 'app/src/main/java/com/example/bicyclesafety'
res = base / 'app/src/main/res/drawable-nodpi'
activity = (java / 'MainActivity.java').read_text(encoding='utf-8')
prefs = (java / 'AppPrefs.java').read_text(encoding='utf-8')
colors = (java / 'NavArrowColors.java').read_text(encoding='utf-8')
screen = (base / 'app/src/main/java/com/example/app/ui/main/MainScreen.kt').read_text(encoding='utf-8')

refs = re.findall(r'R\.drawable\.(\w+)', colors)
options = re.findall(r'new Option\("(\w+)", "([^"]+)",((?:\s*R\.drawable\.\w+,?)+)\)', colors)
checks = {
    '경로선 굵기 14 · 테두리 3': 'ROUTE_LINE_WIDTH = 14f;' in activity and 'ROUTE_LINE_STROKE_WIDTH = 3f;' in activity
        and 'ROUTE_LINE_WIDTH, Color.rgb(44, 114, 235),' in activity,
    '경로선 테두리 진한 남색': 'ROUTE_LINE_STROKE_WIDTH, Color.rgb(13, 40, 105)' in activity and '2f, Color.WHITE' not in activity,
    '색상 6개 · 각 8단계 이미지': len(options) == 6 and all(len(re.findall(r'R\.drawable', o[2])) == 8 for o in options),
    '참조한 이미지 파일이 모두 있음': len(refs) == 48 and all((res / (r + '.png')).exists() for r in refs),
    '빨간색 없음(위험 구역과 구분)': all(o[0] != 'red' for o in options),
    '기본값 파랑 = 기존 화살표': 'DEFAULT_KEY = "blue"' in colors and 'new Option("blue", "파랑",\n                    R.drawable.ic_nav_self_arrow_z10' in colors,
    '모르는 값이면 기본색': 'return OPTIONS[0];' in colors,
    '설정 저장 키': 'NAV_ARROW_COLOR = "nav_arrow_color"' in prefs and 'getString(NAV_ARROW_COLOR, NavArrowColors.DEFAULT_KEY)' in prefs
        and 'putString(key, value)' in prefs,
    '화살표 스타일이 설정 색 사용': 'NavArrowColors.find(AppPrefs.navArrowColor(this)).zoomIcons' in activity
        and 'NAV_ARROW_ICONS' not in activity,
    '안내 중 바로 반영': 'AppPrefs.NAV_ARROW_COLOR.equals(key)' in activity and 'applyNavArrowColor();' in activity
        and 'currentLocationLabel.setStyles(navArrowStyles());' in activity,
    '설정 화면 색 고르기': 'NavArrowColorRow(selected = s.navArrowColor)' in screen and 'painterResource(option.previewIcon)' in screen
        and 'AppPrefs.setString(context, AppPrefs.NAV_ARROW_COLOR, value)' in screen,
}
for name, ok in checks.items():
    print(('PASS' if ok else 'FAIL') + ': ' + name)
assert all(checks.values())
print(f'PASS: {len(checks)} route style / arrow color checks')
