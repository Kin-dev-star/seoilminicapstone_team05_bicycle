# -*- coding: utf-8 -*-
"""서버 API(제보·주행기록·즐겨찾기) 통합 정적 검사 (2026-12-12).
실제 요청 테스트는 server/MainServer/test/ 의 api_test.py (서버 실행 후)."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
api = root.parent / 'server/MainServer/src/com/server/api'
router = (api / 'ApiRouter.java').read_text(encoding='utf-8')
report = (api / 'ReportApi.java').read_text(encoding='utf-8')
ride = (api / 'RideApi.java').read_text(encoding='utf-8')
fav = (api / 'FavoriteApi.java').read_text(encoding='utf-8')
tables = (api / 'DataTables.java').read_text(encoding='utf-8')
codec = (root / 'app/src/main/java/com/example/bicyclesafety/data/JsonCodec.java').read_text(encoding='utf-8')
repos = (root / 'app/src/main/java/com/example/bicyclesafety/data/AppRepositories.java').read_text(encoding='utf-8')

def keys(fn):  # JsonCodec 의 o.put("키") 목록 (앱이 보내고 읽는 이름)
    part = codec[codec.index(f'static JSONObject {fn}('):]
    part = part[:part.index('}')]
    return set(re.findall(r'o\.put\("(\w+)"', part))

checks = {
    'ApiRouter 연결 3개 (equals, ?id= 방식)': all(f'if (p.equals("/api/{n}")) return {c}.handle(context, request);' in router
        for n, c in [('reports', 'ReportApi'), ('rides', 'RideApi'), ('favorites', 'FavoriteApi')]),
    '시작 시 데이터 테이블 자동 생성': 'DataTables.ensure(context);' in router and tables.count('CREATE TABLE IF NOT EXISTS') == 3,
    '제보 응답 키 = 앱 JsonCodec.report': all(f'"{k}"' in report for k in keys('report')),
    '주행 응답 키 = 앱 JsonCodec.ride': all(f'"{k}"' in ride for k in keys('ride')),
    '즐겨찾기 응답 키 = 앱 JsonCodec.favorite': all(f'"{k}"' in fav for k in keys('favorite')),
    '등록 응답에 item (앱이 getJSONObject("item"))': all('ApiValues.okItem(' in s for s in [report, ride, fav]),
    'ResultSet은 연결 안에서만 읽음': all('try (ResultSet rs = ps.executeQuery())' in s for s in [report, ride, fav]),
    '본인 것만: 주행 조회': 'WHERE kakao_id = ? ORDER BY started_at DESC' in ride,
    '본인 것만: 즐겨찾기 조회·수정·삭제': 'WHERE kakao_id = ? ORDER BY FIELD' in fav and 'WHERE id = ? AND kakao_id = ?' in fav
        and fav.count('AND kakao_id = ?') >= 3,
    'kakao_id는 토큰으로만 (본문에서 안 읽음)': all('requireUser(request)' in s and '"kakaoId"' not in s for s in [ride, fav])
        and 'requireUser(request)' in report,
    'id는 서버가 생성': all('UUID.randomUUID()' in s for s in [report, ride, fav]),
    '집·회사 하나만 (덮어쓰기)': 'findIdByType' in fav and 'AND type = ? AND id <> ?' in fav,
    '즐겨찾기 저장은 트랜잭션': 'c.setAutoCommit(false)' in fav and 'c.rollback()' in fav,
    '오류를 삼키지 않음 (catch 후 빈 처리 없음)': all('catch (Exception e) {}' not in s and 'catch(Exception e){}' not in s for s in [report, ride, fav]),
    '값은 모두 PreparedStatement (문자열 이어 붙인 SQL 없음)': all(not re.search(r'prepareStatement\([^)]*"\s*\+\s*(?!")\w', s) for s in [report, ride, fav]),
    '앱 서버 저장 스위치 3개 켜짐': all(f'USE_SERVER_FOR_{n} = true' in repos for n in ['FAVORITES', 'RIDES', 'REPORTS']),
}
for name, ok in checks.items():
    if not ok:
        raise AssertionError('FAIL: ' + name)
print(f'PASS: {len(checks)} server api integration checks')
