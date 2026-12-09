# -*- coding: utf-8 -*-
"""로그아웃 후 재로그인(계정 선택) · 회원 탈퇴 · 새 로고 정적 검사 (2026-12-09)."""
from pathlib import Path

root = Path(__file__).resolve().parents[1]
repo = root.parent
src = root / 'app/src/main/java'
auth = (src / 'com/example/bicyclesafety/KakaoAuthManager.java').read_text(encoding='utf-8')
main = (src / 'com/example/bicyclesafety/MainActivity.java').read_text(encoding='utf-8')
screen = (src / 'com/example/app/ui/main/MainScreen.kt').read_text(encoding='utf-8')
bridge = (src / 'com/example/app/ui/BikeUiBridge.kt').read_text(encoding='utf-8')
app = (src / 'com/example/app/ui/BikeApp.kt').read_text(encoding='utf-8')
local = {n: (src / 'com/example/bicyclesafety/data' / n).read_text(encoding='utf-8')
         for n in ['LocalFavoriteRepository.java', 'LocalRideRecordRepository.java', 'LocalReportRepository.java']}
router = (repo / 'server/MainServer/src/com/server/api/ApiRouter.java').read_text(encoding='utf-8')
service = (repo / 'server/MainServer/src/com/server/auth/AuthService.java').read_text(encoding='utf-8')
res = root / 'app/src/main/res'
colors = (res / 'values/bike_colors.xml').read_text(encoding='utf-8')

login = auth[auth.index('public static void login('):auth.index('private static boolean cancelled')]
withdraw = auth[auth.index('public static void withdraw('):auth.index('/** 카카오 로그아웃')]
logout = auth[auth.index('public static void logout('):]
after = auth[auth.index('private static void afterKakaoLogin('):auth.index('private static String nicknameOf')]
dialog = screen[screen.index('private fun MyPageBody('):screen.index('private fun RideRecordsSection')]

checks = {
    # 재로그인: 로그아웃 후엔 카카오톡 자동 로그인 대신 계정 선택
    'Prompt import': 'import com.kakao.sdk.auth.model.Prompt;' in auth,
    '계정 선택 로그인': 'Collections.singletonList(Prompt.SELECT_ACCOUNT)' in login,
    '계정 선택이 카카오톡보다 먼저': login.index('forceAccountSelect(activity)') < login.index('isKakaoTalkLoginAvailable'),
    '로그아웃하면 표시 켬': 'setForceAccountSelect(app, true)' in logout,
    '로그인 성공하면 표시 끔': 'setForceAccountSelect(context, false)' in after,
    # 탈퇴: 서버 → 카카오 연결 끊기 → 이 폰 데이터
    '서버 DELETE /api/me': '"DELETE", "/api/me"' in withdraw,
    '서버 실패면 아무것도 안 지움': withdraw.count('listener.onResult(false') == 2 and withdraw.count('return;') >= 2,
    '카카오 연결 끊기': 'UserApiClient.getInstance().unlink(' in auth,
    '이 폰 저장소 이름이 실제와 같음': all(f'"{n}"' in auth for n in ['local_favorites', 'local_ride_records', 'local_hazard_reports'])
        and '"local_favorites"' in local['LocalFavoriteRepository.java']
        and '"local_ride_records"' in local['LocalRideRecordRepository.java']
        and '"local_hazard_reports"' in local['LocalReportRepository.java'],
    '탈퇴 후 다음 로그인도 계정 선택': 'setForceAccountSelect(app, true);\n    }' in auth,
    'MainActivity 탈퇴 처리': 'public void onKakaoWithdrawRequested()' in main and 'KakaoAuthManager.withdraw(this,' in main,
    '화면 연결 (Bridge·BikeApp·MainScreen)': 'onKakaoWithdraw = { activity.onKakaoWithdrawRequested() }' in bridge
        and 'onKakaoWithdraw = onKakaoWithdraw,' in app and screen.count('onKakaoWithdraw = onKakaoWithdraw,') >= 2,
    '탈퇴 확인 창': '"회원 탈퇴할까요?"' in dialog and '되돌릴 수 없어요' in dialog and '"탈퇴하기"' in dialog and '"취소"' in dialog,
    '로그인 상태에서만 탈퇴 표시': 'if (account.loggedIn && !account.busy)' in dialog,
    '탈퇴 후 기록·즐겨찾기 새로 읽음': 'key(account.loggedIn)' in dialog,
    'Dialog import': 'import androidx.compose.ui.window.Dialog' in screen,
    # 서버
    'DELETE /api/me 경로': 'if (m.equals("DELETE")) return withdraw(request);' in router,
    '본인만 삭제 (requireUser)': 'long kakaoId = auth.requireUser(request);\n        auth.deleteUser(kakaoId);' in router,
    '5개 테이블 한 번에 (트랜잭션)': 'c.setAutoCommit(false)' in service and 'c.rollback()' in service
        and '"hazard_report", "ride_record", "favorite_place", "user_session", "kakao_user"' in service,
    '없는 테이블은 건너뜀 (1146)': 'e.getErrorCode() != 1146' in service,
    # 로고
    '아이콘 배경 남색': '<color name="bike_launcher_bg">#FF091A38</color>' in colors,
    '전경 이미지·예전 아이콘 파일': (res / 'drawable-nodpi/bike_launcher_foreground.png').exists()
        and all((res / f'mipmap-{d}/ic_launcher.webp').exists() and (res / f'mipmap-{d}/ic_launcher_round.webp').exists()
                for d in ['mdpi', 'hdpi', 'xhdpi', 'xxhdpi', 'xxxhdpi']),
}
for name, ok in checks.items():
    if not ok:
        raise AssertionError('FAIL: ' + name)
print(f'PASS: {len(checks)} relogin / withdraw / logo checks')
