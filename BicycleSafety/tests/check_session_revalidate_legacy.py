# -*- coding: utf-8 -*-
"""앱 시작 시 서버 세션 재확인 + 서버 예전 숫자 주소 차단 정적 검사 (2026-12-09)."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
repo = root.parent
src = root / 'app/src/main/java/com/example/bicyclesafety'
auth = (src / 'KakaoAuthManager.java').read_text(encoding='utf-8')
main = (src / 'MainActivity.java').read_text(encoding='utf-8')
server = repo / 'server/MainServer'
client = (server / 'src/com/server/ClientService.java').read_text(encoding='utf-8')
config = (server / 'src/com/server/ServerConfig.java').read_text(encoding='utf-8')
example = (server / 'server.properties.example').read_text(encoding='utf-8')

reval = auth[auth.index('public static void revalidate'):auth.index('public interface WithdrawListener')]
checks = {
    # 앱: 세션 재확인
    '재확인 함수 있음': 'public static void revalidate(Context context, Listener listener)' in auth,
    '서버 인증된 세션만 확인': '!saved.serverVerified' in reval and 'saved.sessionToken.isEmpty()' in reval,
    'GET /api/me 로 확인': '"GET", "/api/me"' in reval,
    '5초 제한 (서버 꺼짐에 오래 안 기다림)': 'SERVER_VERIFY_TIMEOUT_MS, SERVER_VERIFY_TIMEOUT_MS' in reval,
    '401일 때만 바꿈': 'error.status != 401' in reval,
    '그사이 다시 로그인했으면 그대로': 'saved.sessionToken.equals(current.sessionToken)' in reval,
    '401이면 이 폰 로그인은 유지·서버 인증만 해제': 'new UserSession(saved.kakaoId, saved.nickname, "", false, 0)' in reval,
    '서버 꺼짐·네트워크 오류는 그대로 유지': 'catch (Exception error)' in reval and 'SessionStore.clear' not in reval,
    '화면 안내는 메인 스레드': 'MAIN.post(() -> listener.onResult(local, SESSION_EXPIRED_MESSAGE))' in reval,
    '한국어 안내 문구': '다시 로그인해 주세요' in auth,
    'MainActivity 시작 시 호출': 'KakaoAuthManager.revalidate(this,' in main,
    '화면 종료 후엔 반영 안 함': 'KakaoAuthManager.revalidate(this, (session, message) -> {\n            if (!isDestroyed())' in main,
    # 서버: 예전 숫자 주소 기본 차단
    '설정 항목 legacyEnabled': 'public final boolean legacyEnabled;' in config,
    '기본값 false': '"legacy.enabled", "LEGACY_ENABLED", "false"' in config,
    '꺼져 있으면 404': 'ServerConfig.current().legacyEnabled' in client and '없는 주소입니다.' in client,
    'API 처리 결과 null이면 500 (연결 끊김 방지)': 'if(response==null) response=ApiResponse.error(500' in client,
    '예시 설정에 legacy.enabled=false': 'legacy.enabled=false' in example,
}
for name, ok in checks.items():
    if not ok:
        raise AssertionError('FAIL: ' + name)
print(f'PASS: {len(checks)} session revalidate / legacy block checks')
