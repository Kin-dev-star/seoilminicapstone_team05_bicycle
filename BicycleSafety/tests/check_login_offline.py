# -*- coding: utf-8 -*-
"""서버가 꺼져도 로그인이 버티는지 정적 검사 (2026-12-07)."""
from pathlib import Path
import re

root = Path(__file__).resolve().parents[1]
java = root / 'app/src/main/java/com/example/bicyclesafety'
auth = (java / 'KakaoAuthManager.java').read_text(encoding='utf-8')
api = (java / 'data/ApiClient.java').read_text(encoding='utf-8')
checked = 0

def expect(cond, msg):
    global checked
    checked += 1
    assert cond, msg

# 1) 로그인 서버 확인만 5초, 다른 API 기본값은 그대로
expect('SERVER_VERIFY_TIMEOUT_MS = 5000' in auth, '로그인 서버 확인 시간 제한 5초 상수')
expect(re.search(r'"/api/auth/kakao", body, null,\s*SERVER_VERIFY_TIMEOUT_MS, SERVER_VERIFY_TIMEOUT_MS', auth),
       '/api/auth/kakao 요청에 5초 시간 제한 사용')
expect('DEFAULT_CONNECT_TIMEOUT_MS = 8000' in api and 'DEFAULT_READ_TIMEOUT_MS = 12000' in api,
       '다른 API 기본 시간 제한은 8초/12초 그대로')
expect('DEFAULT_CONNECT_TIMEOUT_MS, DEFAULT_READ_TIMEOUT_MS)' in api, '기존 request()는 기본값으로 위임')
expect(len(re.findall(r'setConnectTimeout\(', api)) == 1, '시간 제한 설정은 한 곳에서만')

# 2) 실패 문구는 한국어 안내, 영어 오류는 로그에만
expect('"로그인 완료 · 지금은 서버에 연결할 수 없어 이 폰에만 저장돼요"' in auth, '서버 실패 안내 문구')
expect('message = SERVER_UNAVAILABLE_MESSAGE;' in auth, '실패 시 안내 문구 사용')
expect('서버 검증 실패: " + error.getMessage()' not in auth, '화면 문구에 오류 내용(getMessage)을 붙이지 않음')
expect('Log.w(TAG, "서버 토큰 검증 실패", error)' in auth, '오류 내용은 로그에 남김')

# 3) 실패해도 세션은 폰에 저장되고 네트워크는 백그라운드에서
expect('SessionStore.save(app, session);' in auth, '실패해도 세션 저장')
expect('NETWORK.execute(' in auth and 'MAIN.post(() -> listener.onResult(result, text))' in auth,
       '네트워크는 백그라운드, 결과는 메인 스레드')

print(f'PASS: {checked} login offline checks')
