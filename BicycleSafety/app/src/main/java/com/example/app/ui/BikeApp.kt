package com.example.app.ui

import com.example.bicyclesafety.KakaoRouteRepository

import android.content.Context
import android.util.Log
import android.graphics.Color as AndroidColor
import androidx.activity.ComponentActivity
import androidx.activity.SystemBarStyle
import androidx.activity.compose.LocalActivity
import androidx.activity.enableEdgeToEdge
import androidx.compose.material3.MaterialTheme
import androidx.compose.material3.lightColorScheme
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.SideEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.runtime.snapshotFlow
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.Modifier
import androidx.compose.ui.input.pointer.pointerInput
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.fillMaxSize
import com.example.app.ui.loading.BikeLoadingScreen
import com.example.app.ui.main.MainScreen
import com.example.app.ui.theme.Soft
import kotlinx.coroutines.delay
import kotlinx.coroutines.flow.drop

private val AppColors = lightColorScheme(primary = Color(0xFF1A5FD6))

private const val PREFS = "bike_settings"
private const val KEY_BLACK = "black_theme"
/** Logcat 검색어: BicycleSafetyStartup (MainActivity와 같은 태그) */
private const val STARTUP_TAG = "BicycleSafetyStartup"
/** 로딩 화면이 지도 준비를 최대 몇 ms까지 기다릴지 */
private const val MAP_WAIT_LIMIT_MS = 8000L

/**
 * 앱 전체 화면: 로딩화면 → (최소 로딩 시간 + 지도 준비 완료 + 자전거가 화면 밖으로 나가면) → 메인 화면.
 * 메인 화면(지도)은 처음부터 로딩 화면 아래에 만들어져 있어서, 로딩 중에 지도가 미리 불러와짐.
 * Activity 에서 `setContent { BikeApp() }` 한 줄로 씀.
 *
 * @param loadInitialData 앱 시작 시 할 로딩 작업 (지도 초기화, 데이터 불러오기 등). 기본값은 임시로 1.5초 대기
 */
@Composable
fun BikeApp(
    mapContent: @Composable (Modifier) -> Unit,
    onAnalyzeRoute: (String, String, Int, KakaoRouteRepository.PlaceOption?, KakaoRouteRepository.PlaceOption?) -> Unit,
    onSelectRoute: (Int) -> Unit,
    onSearchPlaces: (Int, String, Boolean) -> Unit,
    onApplyGpsOrigin: () -> Unit,
    gpsOrigin: GpsOriginSelection?,
    placeSearchUi: PlaceSearchUiState,
    onMyLocation: () -> Unit,
    onRouteFormChanged: () -> Unit,
    routeUiState: RouteUiState,
    onStartGuidance: () -> Unit,
    proximityWarning: String?,
    navUiState: NavUiState = NavUiState(),
    onEndGuidance: () -> Unit = {},
    onReroute: () -> Unit = {},
    onSearchDestination: (String) -> Unit = {},
    onClearRoute: () -> Unit = {},
    recentRoutes: List<RecentRouteUi> = emptyList(),
    onRecentRoute: (Int) -> Unit = {},
    onRemoveRecentRoute: (Int) -> Unit = {},
    onGuideFromMyLocation: () -> Unit = {},
    onPreviewLayout: (Int) -> Unit = {},
    onRecenter: () -> Unit = {},
    onSimulateGuidance: () -> Unit = {},
    onSimulateDetour: () -> Unit = {},
    account: AccountUi = AccountUi(),
    onKakaoLogin: () -> Unit = {},
    onKakaoLogout: () -> Unit = {},
    onKakaoWithdraw: () -> Unit = {},
    loadInitialData: suspend () -> Unit = { delay(1500) },
    /** 카카오맵 첫 준비가 끝났는지 (BikeUiBridge가 전달). 미리보기 등에서는 기본 true */
    mapReady: Boolean = true,
) {
    var minLoadingDone by remember { mutableStateOf(false) }
    var mapWaitTimedOut by remember { mutableStateOf(false) }
    // 로딩 화면은 (최소 표시 시간) + (지도 준비 완료)를 모두 기다림.
    // 지도가 너무 오래 걸리면 MAP_WAIT_LIMIT_MS 뒤에는 그냥 넘어감 (네트워크·인증 문제로 갇히지 않게)
    val dataReady = minLoadingDone && (mapReady || mapWaitTimedOut)
    var showMain by rememberSaveable { mutableStateOf(false) }
    val activity = LocalActivity.current as? ComponentActivity

    // 지난번에 고른 테마 불러오기 (처음 한 번)
    remember {
        activity?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.let { Soft.isBlack = it.getBoolean(KEY_BLACK, false) }
        true
    }

    LaunchedEffect(Unit) {
        try { loadInitialData() } finally { minLoadingDone = true }
    }
    val latestMapReady by rememberUpdatedState(mapReady)
    LaunchedEffect(Unit) {
        delay(MAP_WAIT_LIMIT_MS)
        if (!latestMapReady) Log.w(STARTUP_TAG, "지도 준비 대기 시간 초과 → 로딩 화면 종료")
        mapWaitTimedOut = true
    }

    // 느린 에뮬레이터에서 로딩 애니메이션 완료 이벤트가 누락되어도 메인 화면으로 진행.
    LaunchedEffect(dataReady, showMain) {
        if (dataReady && !showMain) {
            delay(2500)
            showMain = true
        }
    }

    // 상태바 아이콘 색: 로딩(파란 배경)·블랙 테마는 흰색, 밝은 테마 메인은 검은색
    val lightBars = showMain && !Soft.isBlack
    SideEffect { activity?.let { applySystemBars(it, lightBackground = lightBars) } }

    // 테마를 바꾸면 저장해서 다음에 앱을 켤 때도 유지
    LaunchedEffect(Unit) {
        snapshotFlow { Soft.isBlack }.drop(1).collect { value ->
            activity?.getSharedPreferences(PREFS, Context.MODE_PRIVATE)?.edit()?.putBoolean(KEY_BLACK, value)?.apply()
        }
    }

    // 시작 단계 진단 로그: 검은 화면일 때 Logcat에서 BicycleSafetyStartup으로 어디까지 왔는지 확인
    LaunchedEffect(showMain) {
        Log.i(STARTUP_TAG, "Compose screen=${if (showMain) "MAIN" else "LOADING"}")
    }

    MaterialTheme(colorScheme = AppColors) {
        // 2026-12-02: 메인 화면(카카오맵 포함)을 앱 시작부터 만들어 두고, 로딩 화면을 그 위에 덮습니다.
        // → 로딩 애니메이션이 도는 동안 지도가 뒤에서 미리 불러와지고, 로딩이 끝나면 바로 지도가 보임.
        // 지도 화면 자체에는 투명도 애니메이션을 걸지 않고 로딩 화면만 즉시 치움
        // (전환 애니메이션 중 지도 표면이 검게 남던 11/25 문제를 피하기 위함).
        Box(Modifier.fillMaxSize()) {
            MainScreen(
                mapContent = mapContent,
                onAnalyzeRoute = onAnalyzeRoute,
                onSelectRoute = onSelectRoute,
                onSearchPlaces = onSearchPlaces,
                onApplyGpsOrigin = onApplyGpsOrigin,
                gpsOrigin = gpsOrigin,
                placeSearchUi = placeSearchUi,
                onMyLocation = onMyLocation,
                onRouteFormChanged = onRouteFormChanged,
                routeUiState = routeUiState,
                onStartGuidance = onStartGuidance,
                proximityWarning = proximityWarning,
                navUiState = navUiState,
                onEndGuidance = onEndGuidance,
                onReroute = onReroute,
                onSearchDestination = onSearchDestination,
                onClearRoute = onClearRoute,
                recentRoutes = recentRoutes,
                onRecentRoute = onRecentRoute,
                onRemoveRecentRoute = onRemoveRecentRoute,
                onGuideFromMyLocation = onGuideFromMyLocation,
                onPreviewLayout = onPreviewLayout,
                onRecenter = onRecenter,
                onSimulateGuidance = onSimulateGuidance,
                onSimulateDetour = onSimulateDetour,
                account = account,
                onKakaoLogin = onKakaoLogin,
                onKakaoLogout = onKakaoLogout,
                onKakaoWithdraw = onKakaoWithdraw,
            )
            if (!showMain) {
                BikeLoadingScreen(
                    // 로딩 중에는 뒤에 있는 지도·버튼이 눌리지 않게 터치를 모두 막음
                    modifier = Modifier.pointerInput(Unit) {
                        awaitPointerEventScope {
                            while (true) awaitPointerEvent().changes.forEach { it.consume() }
                        }
                    },
                    isLoading = !dataReady,
                    onFinished = { showMain = true },
                )
            }
        }
    }
}

private fun applySystemBars(activity: ComponentActivity, lightBackground: Boolean) {
    val style = if (lightBackground) {
        SystemBarStyle.light(AndroidColor.TRANSPARENT, AndroidColor.TRANSPARENT)
    } else {
        SystemBarStyle.dark(AndroidColor.TRANSPARENT)
    }
    activity.enableEdgeToEdge(statusBarStyle = style, navigationBarStyle = style)
}
