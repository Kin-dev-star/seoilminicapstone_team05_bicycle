package com.example.bicyclesafety;

import java.util.Collections;
import com.kakao.sdk.auth.model.Prompt;
import android.app.Activity;
import android.content.Context;
import android.os.Handler;
import android.os.Looper;
import android.util.Log;

import com.example.bicyclesafety.data.ApiClient;
import com.example.bicyclesafety.data.SessionStore;
import com.example.bicyclesafety.data.UserSession;
import com.kakao.sdk.auth.model.OAuthToken;
import com.kakao.sdk.common.model.ClientError;
import com.kakao.sdk.common.model.ClientErrorCause;
import com.kakao.sdk.user.UserApiClient;
import com.kakao.sdk.user.model.Account;
import com.kakao.sdk.user.model.Profile;
import com.kakao.sdk.user.model.User;

import org.json.JSONObject;

import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;

import kotlin.Unit;
import kotlin.jvm.functions.Function2;

/**
 * 카카오 로그인 + 서버 토큰 검증.
 * 1) 카카오톡 앱(없으면 카카오계정 웹)으로 로그인 → 카카오 액세스 토큰
 * 2) 토큰을 팀 서버 POST /api/auth/kakao 로 보냄 → 서버가 카카오에 토큰을 확인(우리 앱에서 발급됐는지 app_id 검사)
 *    → 서버 세션 토큰 발급
 * 3) 세션을 SessionStore에 저장. 서버 주소가 없거나 서버 검증이 실패하면 '검증 안 됨' 상태로 표시합니다.
 * 앱은 카카오 액세스 토큰을 저장하지 않고 서버 세션 토큰만 저장합니다.
 */
public final class KakaoAuthManager {
    private KakaoAuthManager() {}
    private static final String TAG = "BicycleSafety";
    private static final ExecutorService NETWORK = Executors.newSingleThreadExecutor();
    private static final Handler MAIN = new Handler(Looper.getMainLooper());
    /** 로그인 서버 확인 시간 제한: 서버가 꺼져 있을 때 로그인 결과를 오래 기다리지 않게 (다른 API는 ApiClient 기본값) */
    private static final int SERVER_VERIFY_TIMEOUT_MS = 5000;
    /** 서버 확인 실패 시 화면 문구 (영어 오류 내용은 로그에만 남김) */
    static final String SERVER_UNAVAILABLE_MESSAGE = "로그인 완료 · 지금은 서버에 연결할 수 없어 이 폰에만 저장돼요";

    /** 로그아웃·탈퇴 뒤 다음 로그인은 카카오톡 자동 로그인 대신 계정 선택부터 (2026-12-09) */
    private static final String LOGIN_PREFS = "kakao_login_prefs";
    private static final String KEY_FORCE_SELECT = "force_account_select";

    private static void setForceAccountSelect(Context context, boolean on) {
        context.getApplicationContext().getSharedPreferences(LOGIN_PREFS, Context.MODE_PRIVATE)
                .edit().putBoolean(KEY_FORCE_SELECT, on).apply();
    }

    private static boolean forceAccountSelect(Context context) {
        return context.getApplicationContext().getSharedPreferences(LOGIN_PREFS, Context.MODE_PRIVATE)
                .getBoolean(KEY_FORCE_SELECT, false);
    }

    public interface Listener {
        /** session == null 이면 로그인 실패/취소. message는 화면에 보여 줄 안내 */
        void onResult(UserSession session, String message);
    }

    public static void login(Activity activity, Listener listener) {
        if (BuildConfig.KAKAO_NATIVE_APP_KEY.isEmpty()) {
            listener.onResult(null, "카카오 네이티브 앱 키가 없습니다. local.properties를 확인하세요.");
            return;
        }
        Function2<OAuthToken, Throwable, Unit> accountCallback = (token, error) -> {
            if (error != null) {
                listener.onResult(null, cancelled(error) ? "로그인을 취소했어요." : "카카오 로그인 실패: " + error.getMessage());
            } else if (token != null) {
                afterKakaoLogin(activity, token.getAccessToken(), listener);
            }
            return Unit.INSTANCE;
        };
        try {
            if (forceAccountSelect(activity)) {
                // 로그아웃·탈퇴 후: 카카오톡이 바로 같은 계정으로 들어가지 않게 카카오계정 '계정 선택' 화면부터
                UserApiClient.getInstance().loginWithKakaoAccount(activity,
                        Collections.singletonList(Prompt.SELECT_ACCOUNT), accountCallback);
            } else if (UserApiClient.getInstance().isKakaoTalkLoginAvailable(activity)) {
                UserApiClient.getInstance().loginWithKakaoTalk(activity, (token, error) -> {
                    if (error != null) {
                        if (cancelled(error)) {
                            listener.onResult(null, "로그인을 취소했어요.");
                        } else {
                            // 카카오톡에 연결된 계정이 없는 경우 등: 카카오계정(웹) 로그인으로 다시 시도
                            UserApiClient.getInstance().loginWithKakaoAccount(activity, accountCallback);
                        }
                    } else if (token != null) {
                        afterKakaoLogin(activity, token.getAccessToken(), listener);
                    }
                    return Unit.INSTANCE;
                });
            } else {
                UserApiClient.getInstance().loginWithKakaoAccount(activity, accountCallback);
            }
        } catch (Exception error) {
            Log.e(TAG, "카카오 로그인 시작 실패", error);
            listener.onResult(null, "카카오 로그인을 시작하지 못했습니다: " + error.getMessage());
        }
    }

    private static boolean cancelled(Throwable error) {
        return error instanceof ClientError && ((ClientError) error).getReason() == ClientErrorCause.Cancelled;
    }

    /** 카카오 사용자 정보(닉네임) 확인 후 서버 검증 */
    private static void afterKakaoLogin(Context context, String accessToken, Listener listener) {
        setForceAccountSelect(context, false);
        UserApiClient.getInstance().me((user, error) -> {
            long kakaoId = 0;
            String nickname = "";
            if (user != null) {
                kakaoId = user.getId() == null ? 0 : user.getId();
                nickname = nicknameOf(user);
            } else if (error != null) {
                Log.w(TAG, "카카오 사용자 정보 조회 실패", error);
            }
            verifyWithServer(context, accessToken, kakaoId, nickname, listener);
            return Unit.INSTANCE;
        });
    }

    private static String nicknameOf(User user) {
        Account account = user.getKakaoAccount();
        Profile profile = account == null ? null : account.getProfile();
        String nickname = profile == null ? null : profile.getNickname();
        return nickname == null ? "" : nickname;
    }

    private static void verifyWithServer(Context context, String accessToken, long kakaoId, String nickname,
                                         Listener listener) {
        Context app = context.getApplicationContext();
        if (!ApiClient.isConfigured()) {
            UserSession local = new UserSession(kakaoId, nickname, "", false, 0);
            SessionStore.save(app, local);
            listener.onResult(local, "카카오 로그인 완료 · 서버 주소가 없어 서버 검증은 하지 않았어요.");
            return;
        }
        NETWORK.execute(() -> {
            UserSession session;
            String message;
            try {
                JSONObject body = new JSONObject();
                body.put("accessToken", accessToken);
                JSONObject res = ApiClient.request("POST", "/api/auth/kakao", body, null,
                        SERVER_VERIFY_TIMEOUT_MS, SERVER_VERIFY_TIMEOUT_MS);
                session = new UserSession(res.optLong("kakaoId", kakaoId),
                        res.optString("nickname", nickname), res.optString("sessionToken", ""),
                        true, res.optLong("expiresAt", 0));
                message = "로그인 완료 · 서버 인증됨";
            } catch (Exception error) {
                Log.w(TAG, "서버 토큰 검증 실패", error);
                session = new UserSession(kakaoId, nickname, "", false, 0);
                message = SERVER_UNAVAILABLE_MESSAGE;
            }
            SessionStore.save(app, session);
            final UserSession result = session;
            final String text = message;
            MAIN.post(() -> listener.onResult(result, text));
        });
    }

    /** 앱 시작 시 서버 세션이 끝났을 때 화면 문구 */
    static final String SESSION_EXPIRED_MESSAGE = "로그인이 만료됐어요 · 마이페이지에서 다시 로그인해 주세요";

    /**
     * 앱 시작 시 저장된 서버 세션이 아직 유효한지 GET /api/me 로 확인 (2026-12-09).
     * - 서버가 401(세션 없음·만료·서버 DB 초기화)을 주면: 이 폰 로그인은 유지하되 '서버 인증 안 됨'으로 바꾸고 안내.
     *   그대로 두면 서버 저장 기능이 계속 401만 받음.
     * - 서버가 꺼져 있거나 네트워크 오류면: 아무것도 바꾸지 않음 (다음 실행 때 다시 확인).
     * listener는 상태가 바뀌었을 때만 메인 스레드에서 한 번 호출됩니다.
     */
    public static void revalidate(Context context, Listener listener) {
        Context app = context.getApplicationContext();
        UserSession saved = SessionStore.load(app);
        if (saved == null || !saved.serverVerified || saved.sessionToken.isEmpty() || !ApiClient.isConfigured()) return;
        NETWORK.execute(() -> {
            try {
                ApiClient.request("GET", "/api/me", null, saved.sessionToken,
                        SERVER_VERIFY_TIMEOUT_MS, SERVER_VERIFY_TIMEOUT_MS);
            } catch (ApiClient.ApiException error) {
                if (error.status != 401) return;
                UserSession current = SessionStore.load(app);
                // 확인하는 사이 다시 로그인·로그아웃했으면 건드리지 않음
                if (current == null || !saved.sessionToken.equals(current.sessionToken)) return;
                UserSession local = new UserSession(saved.kakaoId, saved.nickname, "", false, 0);
                SessionStore.save(app, local);
                MAIN.post(() -> listener.onResult(local, SESSION_EXPIRED_MESSAGE));
            } catch (Exception error) {
                Log.w(TAG, "세션 확인 실패(서버 꺼짐 등, 그대로 유지)", error);
            }
        });
    }

    public interface WithdrawListener {
        /** done=false 이면 아무것도 지우지 않았음 (message에 이유) */
        void onResult(boolean done, String message);
    }

    /**
     * 회원 탈퇴 (2026-12-09)
     * 1) 서버 인증된 세션이면 DELETE /api/me → 서버의 제보·주행기록·즐겨찾기·세션·회원 정보 삭제.
     *    서버에 연결이 안 되거나 세션이 만료(401)면 여기서 멈춤 (서버 정보가 남은 채 탈퇴되지 않게).
     * 2) 카카오 연결 끊기(unlink) 3) 이 폰의 로그인·즐겨찾기·주행 기록·제보 삭제.
     */
    public static void withdraw(Context context, WithdrawListener listener) {
        Context app = context.getApplicationContext();
        UserSession session = SessionStore.load(app);
        NETWORK.execute(() -> {
            if (session != null && session.serverVerified && !session.sessionToken.isEmpty() && ApiClient.isConfigured()) {
                try {
                    ApiClient.request("DELETE", "/api/me", null, session.sessionToken,
                            SERVER_VERIFY_TIMEOUT_MS, 10000);
                } catch (ApiClient.ApiException error) {
                    Log.w(TAG, "서버 탈퇴 실패", error);
                    String text = error.status == 401
                            ? "로그인이 만료돼 탈퇴하지 못했어요 · 로그아웃 후 다시 로그인해서 탈퇴해 주세요"
                            : "서버에서 회원 정보를 지우지 못했어요 · 잠시 후 다시 시도해 주세요";
                    MAIN.post(() -> listener.onResult(false, text));
                    return;
                } catch (Exception error) {
                    Log.w(TAG, "서버 탈퇴 실패(연결 안 됨)", error);
                    MAIN.post(() -> listener.onResult(false, "서버에 연결할 수 없어 탈퇴하지 못했어요 · 서버가 켜져 있을 때 다시 시도해 주세요"));
                    return;
                }
            }
            MAIN.post(() -> unlinkAndClear(app, listener));
        });
    }

    private static void unlinkAndClear(Context app, WithdrawListener listener) {
        try {
            UserApiClient.getInstance().unlink(error -> {
                clearLocalData(app);
                if (error != null) {
                    Log.w(TAG, "카카오 연결 끊기 실패", error);
                    MAIN.post(() -> listener.onResult(true, "회원 탈퇴했어요 · 카카오 연결 끊기는 실패해 카카오톡 설정에서 직접 끊을 수 있어요"));
                } else {
                    MAIN.post(() -> listener.onResult(true, "회원 탈퇴했어요 · 이 폰의 기록도 모두 지웠어요"));
                }
                return Unit.INSTANCE;
            });
        } catch (Exception error) {
            Log.w(TAG, "카카오 연결 끊기 호출 실패", error);
            clearLocalData(app);
            MAIN.post(() -> listener.onResult(true, "회원 탈퇴했어요 · 카카오 연결 끊기는 실패해 카카오톡 설정에서 직접 끊을 수 있어요"));
        }
    }

    /** 이 폰에 저장된 로그인·즐겨찾기·주행 기록·제보 삭제 (LocalJsonList 저장소 이름과 같아야 함) */
    private static void clearLocalData(Context app) {
        SessionStore.clear(app);
        for (String prefs : new String[]{"local_favorites", "local_ride_records", "local_hazard_reports"}) {
            app.getSharedPreferences(prefs, Context.MODE_PRIVATE).edit().clear().apply();
        }
        setForceAccountSelect(app, true);
    }

    /** 카카오 로그아웃 + 서버 세션 종료(가능하면) + 저장된 세션 삭제 */
    public static void logout(Context context, Runnable done) {
        Context app = context.getApplicationContext();
        UserSession session = SessionStore.load(app);
        SessionStore.clear(app);
        setForceAccountSelect(app, true);
        if (session != null && !session.sessionToken.isEmpty() && ApiClient.isConfigured()) {
            NETWORK.execute(() -> {
                try { ApiClient.request("POST", "/api/auth/logout", new JSONObject(), session.sessionToken); }
                catch (Exception error) { Log.w(TAG, "서버 로그아웃 실패(무시)", error); }
            });
        }
        try {
            UserApiClient.getInstance().logout(error -> {
                if (error != null) Log.w(TAG, "카카오 로그아웃 실패(세션은 삭제됨)", error);
                MAIN.post(done);
                return Unit.INSTANCE;
            });
        } catch (Exception error) {
            Log.w(TAG, "카카오 로그아웃 호출 실패", error);
            MAIN.post(done);
        }
    }
}
