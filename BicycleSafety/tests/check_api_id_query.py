# -*- coding: utf-8 -*-
"""서버 API의 id를 주소 경로가 아니라 ?id= 쿼리로 보내는지 정적 검사 (2026-12-09).

서버 ApiRouter는 주소를 equals로 비교해서 /api/reports/아이디 같은 주소를 잡지 못함.
GET 요청에는 본문을 넣을 수 없어서(안드로이드 HttpURLConnection 오류) 쿼리를 씀.
"""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
data = root / 'app/src/main/java/com/example/bicyclesafety/data'
report = (data / 'ServerReportRepository.java').read_text(encoding='utf-8')
favorite = (data / 'ServerFavoriteRepository.java').read_text(encoding='utf-8')
guide = (root / 'docs/TEAM_INTEGRATION_GUIDE.md').read_text(encoding='utf-8')
checked = 0

def expect(cond, msg):
    global checked
    checked += 1
    assert cond, msg

# 1) 앱: id는 ?id= 쿼리로, URL 인코딩해서
expect('"GET", "/api/reports?id=" + URLEncoder.encode(id, "UTF-8")' in report, '제보 상세: GET /api/reports?id=')
expect('"DELETE", "/api/favorites?id=" + URLEncoder.encode(id, "UTF-8")' in favorite, '즐겨찾기 삭제: DELETE /api/favorites?id=')

# 2) 앱: 경로 뒤에 id를 붙이는 방식이 남아 있지 않음
for path in data.glob('*.java'):
    text = path.read_text(encoding='utf-8')
    expect(not re.search(r'"/api/[a-z]+/"\s*\+', text), f'{path.name}: 경로 뒤에 id를 붙이지 않음')

# 3) 앱: GET 요청에 본문을 넣지 않음 (목록·상세 모두 body null)
for m in re.finditer(r'ApiClient\.request\("GET",[^;]*', report + favorite):
    expect(', null, session)' in m.group(0), 'GET 요청 본문은 null')

# 4) 팀 문서: 새 형식만 안내
expect('`/api/reports?id=제보id`' in guide and '`/api/favorites?id=즐겨찾기id`' in guide, '통합 가이드에 ?id= 형식')
expect('/api/reports/{id}' not in guide and '/api/favorites/{id}' not in guide, '통합 가이드에 예전 {id} 경로 없음')

print(f'PASS: {checked} api id query checks')
