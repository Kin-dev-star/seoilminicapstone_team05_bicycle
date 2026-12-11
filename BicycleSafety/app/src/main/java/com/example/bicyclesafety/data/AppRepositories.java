package com.example.bicyclesafety.data;

import android.content.Context;

/**
 * 화면 코드가 저장소를 얻는 단 하나의 입구. 팀원은 여기서 받은 저장소만 쓰면 됩니다.
 * - 서버 주소(TEAM_API_BASE_URL)가 있고, 카카오 로그인 후 서버 검증된 세션이 있으면 → 서버 저장소
 * - 그 외(서버 미연결·로그인 전) → 휴대폰 안 로컬 저장소
 * 백엔드 API가 아직 없으면 USE_SERVER_FOR_* 값을 false 로 두면 로그인해도 로컬로 동작합니다.
 */
public final class AppRepositories {
    private AppRepositories() {}

    /**
     * 2026-12-12: 서버 API(ReportApi·RideApi·FavoriteApi) 통합 완료 → 세 가지 모두 서버 사용.
     * 서버 인증된 로그인이 아니면(로그인 전·서버 꺼짐) 지금처럼 이 폰에 저장됩니다. 제보 목록은 로그인 없이도 서버에서 봅니다.
     */
    public static boolean USE_SERVER_FOR_FAVORITES = true;
    public static boolean USE_SERVER_FOR_RIDES = true;
    public static boolean USE_SERVER_FOR_REPORTS = true;

    private static UserSession verifiedSession(Context context) {
        if (!ApiClient.isConfigured()) return null;
        UserSession s = SessionStore.load(context);
        return s != null && s.serverVerified && !s.sessionToken.isEmpty() ? s : null;
    }

    public static FavoriteRepository favorites(Context context) {
        UserSession s = verifiedSession(context);
        return USE_SERVER_FOR_FAVORITES && s != null
                ? new ServerFavoriteRepository(s.sessionToken) : new LocalFavoriteRepository(context);
    }

    public static RideRecordRepository rides(Context context) {
        UserSession s = verifiedSession(context);
        return USE_SERVER_FOR_RIDES && s != null
                ? new ServerRideRecordRepository(s.sessionToken) : new LocalRideRecordRepository(context);
    }

    public static ReportRepository reports(Context context) {
        UserSession s = verifiedSession(context);
        if (USE_SERVER_FOR_REPORTS && ApiClient.isConfigured()) {
            return new ServerReportRepository(s == null ? "" : s.sessionToken);
        }
        UserSession local = SessionStore.load(context);
        return new LocalReportRepository(context, local == null ? "" : local.nickname);
    }
}
