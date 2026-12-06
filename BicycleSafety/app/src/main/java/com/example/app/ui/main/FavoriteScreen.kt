package com.example.app.ui.main

import android.content.Context
import androidx.activity.compose.rememberLauncherForActivityResult
import androidx.activity.result.contract.ActivityResultContracts
import androidx.compose.animation.core.animateFloatAsState
import androidx.compose.animation.core.tween
import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.interaction.MutableInteractionSource
import androidx.compose.foundation.interaction.collectIsPressedAsState
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.RowScope
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.heightIn
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.text.BasicTextField
import androidx.compose.foundation.text.KeyboardOptions
import androidx.compose.foundation.text.input.TextFieldLineLimits
import androidx.compose.foundation.text.input.TextFieldState
import androidx.compose.foundation.text.input.clearText
import androidx.compose.foundation.text.input.rememberTextFieldState
import androidx.compose.foundation.text.input.setTextAndPlaceCursorAtEnd
import androidx.compose.foundation.verticalScroll
import androidx.compose.material.icons.Icons
import androidx.compose.material.icons.filled.Edit
import androidx.compose.material.icons.filled.Home
import androidx.compose.material.icons.filled.MyLocation
import androidx.compose.material.icons.filled.Place
import androidx.compose.material.icons.filled.Search
import androidx.compose.material.icons.filled.Work
import androidx.compose.material3.Icon
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.Stable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.rememberCoroutineScope
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.graphics.Color
import androidx.compose.ui.graphics.SolidColor
import androidx.compose.ui.graphics.vector.ImageVector
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.platform.LocalFocusManager
import androidx.compose.ui.semantics.contentDescription
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.text.TextStyle
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.input.ImeAction
import androidx.compose.ui.text.style.TextOverflow
import androidx.compose.ui.unit.Dp
import androidx.compose.ui.unit.dp
import androidx.compose.ui.unit.sp
import androidx.compose.ui.window.Dialog
import com.example.app.ui.theme.Soft
import com.example.app.ui.theme.softInset
import com.example.app.ui.theme.softPressable
import com.example.app.ui.theme.softRaised
import com.example.bicyclesafety.BuildConfig
import com.example.bicyclesafety.KakaoRouteRepository
import com.example.bicyclesafety.data.AppRepositories
import com.example.bicyclesafety.data.FavoritePlace
import com.example.bicyclesafety.data.ResultCallback
import java.util.Locale
import kotlinx.coroutines.Dispatchers
import kotlinx.coroutines.delay
import kotlinx.coroutines.launch
import kotlinx.coroutines.withContext

/*
 * 즐겨찾기 (집 · 회사) 등록 · 수정 · 삭제 (12/2 UI 수정)
 *
 * - 경로 설정 창 '즐겨찾기' 타일 [FavoriteTiles]: 등록한 곳을 누르면 도착지로, 연필 버튼으로 수정 · 삭제, 등록 전이면 눌러서 등록
 * - 마이페이지 '즐겨찾는 장소' [FavoritePlacesCard]: 집 · 회사 줄마다 등록 또는 수정 · 삭제
 * - 저장: data 패키지 AppRepositories.favorites(context) (서버 연결 전엔 휴대폰, 연결되면 서버. HOME / WORK 는 하나씩만 유지)
 * - 장소 찾기: KakaoRouteRepository.searchPlacesCombined (장소 · 주소 통합), 음성 검색, 지금 있는 곳 (ReportSupport.kt 의 현재 위치 · 주소 변환)
 */

private val FavShape = RoundedCornerShape(18.dp)
private val FavFieldShape = RoundedCornerShape(16.dp)
private val FavWellShape = RoundedCornerShape(12.dp)
private val FavPill = RoundedCornerShape(percent = 50)
private val FavDanger = Color(0xFFE5484D)
private const val SEARCH_FAIL = "검색 실패 · 네트워크를 확인해 주세요"
private const val NO_KEY = "카카오 REST 키가 없어 검색할 수 없어요 (local.properties 확인)"

/** 즐겨찾기 종류: 집 · 회사 ([FavoritePlace.type] 과 화면에 쓰는 이름) */
private enum class FavoriteKind(val type: String, val label: String, val objectForm: String, val icon: ImageVector) {
    Home(FavoritePlace.TYPE_HOME, "집", "집을", Icons.Filled.Home),
    Work(FavoritePlace.TYPE_WORK, "회사", "회사를", Icons.Filled.Work),
}

/** 즐겨찾기 → 경로 검색에 넣는 장소 (저장한 좌표 그대로) */
private fun FavoritePlace.toPlaceOption() =
    KakaoRouteRepository.PlaceOption(placeName.ifBlank { address.ifBlank { label } }, address, latitude, longitude)

/** 장소 · 주소 통합 검색 (네트워크를 쓰므로 백그라운드 스레드에서 부름) */
internal fun searchFavoritePlaces(query: String): List<KakaoRouteRepository.PlaceOption> {
    val key = BuildConfig.KAKAO_REST_API_KEY
    check(key.isNotBlank()) { NO_KEY }
    return KakaoRouteRepository.searchPlacesCombined(key, query)
}

/** 집 · 회사 즐겨찾기: 화면에 들어올 때 불러오고, 저장 · 삭제하면 바로 바뀜 (결과는 메인 스레드로 옴) */
@Stable
private class FavoritesState(private val context: Context) {
    /** 불러온 즐겨찾기 (null = 불러오는 중) */
    var items by mutableStateOf<List<FavoritePlace>?>(null)
        private set
    var error by mutableStateOf("")
        private set

    fun of(kind: FavoriteKind): FavoritePlace? = items?.lastOrNull { it.type == kind.type }

    fun load() {
        AppRepositories.favorites(context).list(object : ResultCallback<List<FavoritePlace>> {
            override fun onSuccess(result: List<FavoritePlace>) {
                items = result
                error = ""
            }

            override fun onError(message: String) {
                items = items ?: emptyList()
                error = "즐겨찾기를 불러오지 못했어요 · $message"
            }
        })
    }

    /** [kind] 자리에 [place] 저장 (이미 있으면 수정). 끝나면 onDone(실패 문구, 성공이면 null) */
    fun save(kind: FavoriteKind, place: KakaoRouteRepository.PlaceOption, onDone: (String?) -> Unit) {
        val draft = FavoritePlace(
            of(kind)?.id ?: "", kind.type, kind.label, place.name, place.address, place.latitude, place.longitude,
        )
        AppRepositories.favorites(context).save(draft, object : ResultCallback<FavoritePlace> {
            override fun onSuccess(result: FavoritePlace) {
                items = (items ?: emptyList()).filter { it.id != result.id && it.type != result.type } + result
                error = ""
                onDone(null)
            }

            override fun onError(message: String) = onDone(message.ifBlank { "저장하지 못했어요. 잠시 후 다시 시도해 주세요." })
        })
    }

    /** [kind] 즐겨찾기 삭제. 끝나면 onDone(실패 문구, 성공이면 null) */
    fun delete(kind: FavoriteKind, onDone: (String?) -> Unit) {
        val old = of(kind) ?: return onDone(null)
        AppRepositories.favorites(context).delete(old.id, object : ResultCallback<Boolean> {
            override fun onSuccess(result: Boolean) {
                items = (items ?: emptyList()).filter { it.id != old.id }
                error = ""
                onDone(null)
            }

            override fun onError(message: String) = onDone(message.ifBlank { "삭제하지 못했어요. 잠시 후 다시 시도해 주세요." })
        })
    }
}

@Composable
private fun rememberFavorites(): FavoritesState {
    val context = LocalContext.current
    val state = remember { FavoritesState(context.applicationContext) }
    LaunchedEffect(state) { state.load() }
    return state
}

// ───────────────────────── 경로 설정 창 타일 ─────────────────────────

/**
 * 경로 설정 창 '즐겨찾기': 집 · 회사 타일.
 * 등록한 곳을 누르면 [onPick] 으로 도착지에 넣고, 연필 버튼으로 수정 · 삭제. 등록 전이면 타일을 눌러 등록.
 * [searchPlaces] 는 장소 검색 (백그라운드 스레드에서 부름. 기본은 카카오 장소 · 주소 통합 검색)
 */
@Composable
fun FavoriteTiles(
    onPick: (KakaoRouteRepository.PlaceOption) -> Unit,
    searchPlaces: (String) -> List<KakaoRouteRepository.PlaceOption> = ::searchFavoritePlaces,
) {
    val favorites = rememberFavorites()
    var editing by remember { mutableStateOf<FavoriteKind?>(null) }
    Row(horizontalArrangement = Arrangement.spacedBy(12.dp)) {
        FavoriteKind.entries.forEach { kind ->
            val place = favorites.of(kind)
            FavoriteTile(
                kind = kind,
                place = place,
                loading = favorites.items == null,
                onClick = { if (place != null) onPick(place.toPlaceOption()) else editing = kind },
                onEdit = { editing = kind },
            )
        }
    }
    when {
        favorites.error.isNotEmpty() -> FavNote(favorites.error, FavDanger)
        FavoriteKind.entries.any { favorites.of(it) != null } -> FavNote("누르면 도착지로 들어가요 · 연필을 누르면 수정·삭제")
    }
    editing?.let { kind -> FavoriteEditDialog(kind, favorites, searchPlaces, onDismiss = { editing = null }) }
}

@Composable
private fun RowScope.FavoriteTile(
    kind: FavoriteKind,
    place: FavoritePlace?,
    loading: Boolean,
    onClick: () -> Unit,
    onEdit: () -> Unit,
) {
    Row(
        Modifier
            .weight(1f)
            .height(64.dp)
            .softRaised(FavShape)
            .clip(FavShape)
            .background(Soft.Base)
            .clickable(enabled = !loading, onClick = onClick)
            .padding(start = 8.dp, end = if (place != null) 2.dp else 8.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavWell(kind.icon, size = 36.dp, iconSize = 20.dp)
        Spacer(Modifier.width(8.dp))
        Column(Modifier.weight(1f)) {
            Text(kind.label, color = Soft.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            Text(
                when {
                    loading -> "불러오는 중…"
                    place != null -> place.placeName.ifBlank { place.address }
                    else -> "등록하기"
                },
                color = if (place == null && !loading) Soft.Accent else Soft.TextSub,
                fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis,
            )
        }
        if (place != null) {
            Box(
                Modifier
                    .size(36.dp)
                    .clip(CircleShape)
                    .clickable(onClick = onEdit)
                    .semantics { contentDescription = "${kind.label} 수정·삭제" },
                contentAlignment = Alignment.Center,
            ) {
                Icon(Icons.Filled.Edit, contentDescription = null, tint = Soft.TextSub, modifier = Modifier.size(18.dp))
            }
        }
    }
}

// ───────────────────────── 마이페이지 카드 ─────────────────────────

/**
 * 마이페이지 '즐겨찾는 장소': 집 · 회사 줄마다 등록하거나 수정 · 삭제.
 * [searchPlaces] 는 장소 검색 (백그라운드 스레드에서 부름. 기본은 카카오 장소 · 주소 통합 검색)
 */
@Composable
fun FavoritePlacesCard(
    searchPlaces: (String) -> List<KakaoRouteRepository.PlaceOption> = ::searchFavoritePlaces,
) {
    val favorites = rememberFavorites()
    var editing by remember { mutableStateOf<FavoriteKind?>(null) }
    var deleting by remember { mutableStateOf<FavoriteKind?>(null) }
    Column(
        Modifier
            .fillMaxWidth()
            .softRaised(FavShape)
            .clip(FavShape)
            .background(Soft.Base)
            .padding(vertical = 4.dp)
    ) {
        FavoriteKind.entries.forEachIndexed { i, kind ->
            if (i > 0) FavDivider()
            FavoriteRow(
                kind = kind,
                place = favorites.of(kind),
                loading = favorites.items == null,
                onEdit = { editing = kind },
                onDelete = { deleting = kind },
            )
        }
    }
    if (favorites.error.isNotEmpty()) FavNote(favorites.error, FavDanger)
    else FavNote("등록한 곳은 경로 설정의 '즐겨찾기'를 누르면 바로 도착지가 돼요")
    editing?.let { kind -> FavoriteEditDialog(kind, favorites, searchPlaces, onDismiss = { editing = null }) }
    deleting?.let { kind -> DeleteFavoriteDialog(kind, favorites, onDismiss = { deleting = null }) }
}

@Composable
private fun FavoriteRow(
    kind: FavoriteKind,
    place: FavoritePlace?,
    loading: Boolean,
    onEdit: () -> Unit,
    onDelete: () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .padding(start = 16.dp, end = 12.dp, top = 12.dp, bottom = 12.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        FavWell(kind.icon, size = 40.dp, iconSize = 20.dp)
        Spacer(Modifier.width(12.dp))
        Column(Modifier.weight(1f)) {
            Text(kind.label, color = Soft.Text, fontSize = 15.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
            when {
                loading -> Text("불러오는 중…", color = Soft.TextHint, fontSize = 12.sp, maxLines = 1)
                place != null -> {
                    Text(
                        place.placeName.ifBlank { place.address }, color = Soft.TextSub, fontSize = 13.sp,
                        maxLines = 1, overflow = TextOverflow.Ellipsis,
                    )
                    if (place.address.isNotBlank() && place.address != place.placeName)
                        Text(place.address, color = Soft.TextHint, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                }
                else -> Text("등록된 곳이 없어요", color = Soft.TextHint, fontSize = 12.sp, maxLines = 1)
            }
        }
        Spacer(Modifier.width(8.dp))
        if (!loading) {
            if (place == null) {
                FavButton("등록", onClick = onEdit)
            } else {
                FavButton("수정", onClick = onEdit)
                Spacer(Modifier.width(8.dp))
                FavButton("삭제", textColor = FavDanger, onClick = onDelete)
            }
        }
    }
}

// ───────────────────────── 등록 · 수정 창 ─────────────────────────

/** 집 · 회사 등록 · 수정 창: 장소 검색 (말로도) 또는 지금 있는 곳 → 저장. 이미 등록돼 있으면 삭제도 */
@Composable
private fun FavoriteEditDialog(
    kind: FavoriteKind,
    favorites: FavoritesState,
    searchPlaces: (String) -> List<KakaoRouteRepository.PlaceOption>,
    onDismiss: () -> Unit,
) {
    val context = LocalContext.current
    val scope = rememberCoroutineScope()
    val focus = LocalFocusManager.current
    val current = favorites.of(kind)
    val queryState = rememberTextFieldState()
    val query = queryState.text.toString()
    var results by remember { mutableStateOf<List<KakaoRouteRepository.PlaceOption>>(emptyList()) }
    var status by remember { mutableStateOf("") }
    var picked by remember { mutableStateOf<KakaoRouteRepository.PlaceOption?>(null) }
    var busy by remember { mutableStateOf(false) }
    var locating by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    var confirmDelete by remember { mutableStateOf(false) }

    // 장소 검색: 입력이 0.35초 멈추면 (제보 위치 검색과 같은 방식)
    LaunchedEffect(query) {
        val q = query.trim()
        results = emptyList()
        status = ""
        if (q.length < 2) return@LaunchedEffect
        delay(350)
        status = "검색 중…"
        val found = withContext(Dispatchers.IO) { runCatching { searchPlaces(q) } }
        found.onSuccess {
            results = it.take(6)
            status = if (it.isEmpty()) "검색 결과가 없어요. 다른 이름이나 주소로 검색해 보세요." else ""
        }.onFailure {
            status = if (it is IllegalStateException) it.message ?: SEARCH_FAIL else SEARCH_FAIL
        }
    }
    val voice = rememberVoiceSearch("등록할 장소를 말씀하세요") { spoken -> queryState.setTextAndPlaceCursorAtEnd(spoken) }

    fun pick(place: KakaoRouteRepository.PlaceOption) {
        picked = place
        queryState.clearText()
        message = ""
        focus.clearFocus()
    }

    fun useMyLocation() {
        locating = true
        message = ""
        fetchCurrentLocation(context) { loc ->
            if (loc == null) {
                locating = false
                message = "현재 위치를 가져오지 못했어요. GPS를 켜고 다시 시도하거나 장소를 검색해 주세요."
                return@fetchCurrentLocation
            }
            scope.launch {
                val address = withContext(Dispatchers.IO) {
                    reverseGeocode(BuildConfig.KAKAO_REST_API_KEY, loc.latitude, loc.longitude)
                }
                locating = false
                val coords = String.format(Locale.US, "%.5f, %.5f", loc.latitude, loc.longitude)
                pick(KakaoRouteRepository.PlaceOption(address ?: "현재 위치", address ?: coords, loc.latitude, loc.longitude))
            }
        }
    }
    val locationPermission = rememberLauncherForActivityResult(ActivityResultContracts.RequestMultiplePermissions()) { granted ->
        if (granted.values.any { it }) useMyLocation()
        else message = "위치 권한이 없어 현재 위치를 쓸 수 없어요. 장소를 검색해 주세요."
    }

    fun save() {
        val place = picked ?: return
        busy = true
        message = ""
        favorites.save(kind, place) { error ->
            busy = false
            if (error == null) onDismiss() else message = error
        }
    }

    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(FavShape)
                .background(Soft.Base)
                .verticalScroll(rememberScrollState())
                .padding(20.dp)
        ) {
            Row(verticalAlignment = Alignment.CenterVertically) {
                FavWell(kind.icon, size = 40.dp, iconSize = 20.dp)
                Spacer(Modifier.width(12.dp))
                Column {
                    Text(
                        if (current == null) "${kind.label} 등록" else "${kind.label} 수정",
                        color = Soft.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold,
                    )
                    Text("장소 이름이나 주소로 찾아 주세요", color = Soft.TextSub, fontSize = 12.sp)
                }
            }

            // 지금 등록된 곳 / 새로 고른 곳
            val shown = picked ?: current?.toPlaceOption()
            if (shown != null) {
                Spacer(Modifier.height(16.dp))
                Text(
                    if (picked != null) "새로 고른 곳" else "지금 등록된 곳",
                    color = if (picked != null) Soft.Accent else Soft.TextSub,
                    fontSize = 12.sp, fontWeight = FontWeight.SemiBold,
                )
                Spacer(Modifier.height(6.dp))
                PlaceSummary(shown)
            }

            Spacer(Modifier.height(16.dp))
            FavSearchField(
                state = queryState,
                placeholder = if (current == null) "장소 이름이나 주소 검색" else "바꿀 장소 검색",
                trailing = { VoiceSearchButton(voice, tint = Soft.Accent, boxSize = 32.dp) },
            )
            if (results.isNotEmpty() || status.isNotEmpty()) {
                Column(Modifier.fillMaxWidth().padding(top = 6.dp)) {
                    results.forEach { place ->
                        Column(
                            Modifier
                                .fillMaxWidth()
                                .clip(FavWellShape)
                                .clickable { pick(place) }
                                .padding(horizontal = 10.dp, vertical = 9.dp)
                        ) {
                            Text(place.name, color = Soft.Accent, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                            if (place.address.isNotBlank() && place.address != place.name)
                                Text(place.address, color = Soft.TextSub, fontSize = 11.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                        }
                    }
                    if (status.isNotEmpty())
                        Text(status, color = Soft.TextHint, fontSize = 11.sp, modifier = Modifier.padding(horizontal = 10.dp, vertical = 4.dp))
                }
            }
            Spacer(Modifier.height(12.dp))
            FavButton(
                if (locating) "현재 위치 찾는 중…" else "지금 있는 곳으로",
                icon = Icons.Filled.MyLocation,
                enabled = !locating && !busy,
            ) {
                if (hasLocationPermission(context)) useMyLocation()
                else locationPermission.launch(arrayOf(
                    android.Manifest.permission.ACCESS_FINE_LOCATION,
                    android.Manifest.permission.ACCESS_COARSE_LOCATION,
                ))
            }
            if (message.isNotEmpty()) {
                Text(message, color = FavDanger, fontSize = 12.sp, modifier = Modifier.padding(top = 10.dp))
            }

            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), verticalAlignment = Alignment.CenterVertically) {
                if (current != null) FavButton("삭제", textColor = FavDanger, enabled = !busy) { confirmDelete = true }
                Spacer(Modifier.weight(1f))
                FavButton("취소", textColor = Soft.TextSub, enabled = !busy, onClick = onDismiss)
                Spacer(Modifier.width(10.dp))
                FavPrimaryButton(if (busy) "저장 중…" else "저장", enabled = picked != null && !busy) { save() }
            }
        }
    }

    if (confirmDelete) DeleteFavoriteDialog(kind, favorites, onDismiss = { confirmDelete = false }, onDeleted = onDismiss)
}

/** 삭제 확인 창 */
@Composable
private fun DeleteFavoriteDialog(
    kind: FavoriteKind,
    favorites: FavoritesState,
    onDismiss: () -> Unit,
    onDeleted: () -> Unit = {},
) {
    val place = favorites.of(kind)
    var busy by remember { mutableStateOf(false) }
    var message by remember { mutableStateOf("") }
    Dialog(onDismissRequest = { if (!busy) onDismiss() }) {
        Column(
            Modifier
                .fillMaxWidth()
                .clip(FavShape)
                .background(Soft.Base)
                .padding(22.dp)
        ) {
            Text("${kind.objectForm} 삭제할까요?", color = Soft.Text, fontSize = 17.sp, fontWeight = FontWeight.SemiBold)
            Spacer(Modifier.height(6.dp))
            place?.let {
                Text(
                    it.placeName.ifBlank { it.address }, color = Soft.TextSub, fontSize = 14.sp,
                    maxLines = 1, overflow = TextOverflow.Ellipsis,
                )
            }
            Text("즐겨찾기에서 지워져요. 언제든 다시 등록할 수 있어요.", color = Soft.TextSub, fontSize = 13.sp)
            if (message.isNotEmpty()) {
                Text(message, color = FavDanger, fontSize = 12.sp, modifier = Modifier.padding(top = 8.dp))
            }
            Spacer(Modifier.height(20.dp))
            Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.End) {
                FavButton("취소", textColor = Soft.TextSub, enabled = !busy, onClick = onDismiss)
                Spacer(Modifier.width(12.dp))
                FavButton(if (busy) "삭제 중…" else "삭제", textColor = FavDanger, enabled = !busy) {
                    busy = true
                    message = ""
                    favorites.delete(kind) { error ->
                        busy = false
                        if (error == null) {
                            onDismiss()
                            onDeleted()
                        } else {
                            message = error
                        }
                    }
                }
            }
        }
    }
}

// ───────────────────────── 작은 부품 ─────────────────────────

/** 고른 장소 / 등록된 장소: 오목한 칸 안에 이름과 주소 */
@Composable
private fun PlaceSummary(place: KakaoRouteRepository.PlaceOption) {
    Row(
        Modifier
            .fillMaxWidth()
            .clip(FavWellShape)
            .background(Soft.Base)
            .softInset(FavWellShape)
            .padding(horizontal = 12.dp, vertical = 10.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Place, contentDescription = null, tint = Soft.Accent, modifier = Modifier.size(18.dp))
        Spacer(Modifier.width(10.dp))
        Column(Modifier.weight(1f)) {
            Text(place.name, color = Soft.Text, fontSize = 14.sp, fontWeight = FontWeight.SemiBold,
                maxLines = 1, overflow = TextOverflow.Ellipsis)
            if (place.address.isNotBlank() && place.address != place.name)
                Text(place.address, color = Soft.TextSub, fontSize = 12.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
        }
    }
}

/** 오목한 검색칸 (오른쪽에 음성 검색 버튼) */
@Composable
private fun FavSearchField(
    state: TextFieldState,
    placeholder: String,
    trailing: @Composable () -> Unit,
) {
    Row(
        Modifier
            .fillMaxWidth()
            .heightIn(min = 50.dp)
            .clip(FavFieldShape)
            .background(Soft.Base)
            .softInset(FavFieldShape)
            .padding(start = 14.dp, end = 6.dp, top = 9.dp, bottom = 9.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        Icon(Icons.Filled.Search, contentDescription = null, tint = Soft.TextHint, modifier = Modifier.size(20.dp))
        Spacer(Modifier.width(10.dp))
        BasicTextField(
            state = state,
            modifier = Modifier.weight(1f),
            lineLimits = TextFieldLineLimits.SingleLine,
            textStyle = TextStyle(color = Soft.Text, fontSize = 14.sp),
            cursorBrush = SolidColor(Soft.Accent),
            keyboardOptions = KeyboardOptions(imeAction = ImeAction.Search),
            decorator = { inner ->
                Box(contentAlignment = Alignment.CenterStart) {
                    if (state.text.isEmpty()) Text(placeholder, color = Soft.TextHint, fontSize = 14.sp, maxLines = 1, overflow = TextOverflow.Ellipsis)
                    inner()
                }
            },
        )
        trailing()
    }
}

@Composable
private fun FavWell(icon: ImageVector, size: Dp, iconSize: Dp) {
    Box(
        Modifier
            .size(size)
            .clip(FavWellShape)
            .background(Soft.Base)
            .softInset(FavWellShape),
        contentAlignment = Alignment.Center,
    ) {
        Icon(icon, contentDescription = null, tint = Soft.Accent, modifier = Modifier.size(iconSize))
    }
}

/** 구분선: 어두운 선 아래 밝은 선 (살짝 파인 홈) */
@Composable
private fun FavDivider() {
    Column(Modifier.fillMaxWidth().padding(horizontal = 16.dp)) {
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(Soft.Dark.copy(alpha = if (Soft.isBlack) 0.9f else 0.45f)))
        Spacer(Modifier.fillMaxWidth().height(1.dp).background(Soft.Light))
    }
}

@Composable
private fun FavNote(text: String, color: Color = Soft.TextHint) {
    Text(text, color = color, fontSize = 11.sp, modifier = Modifier.padding(start = 4.dp, top = 8.dp))
}

/** 누르면 오목해지는 작은 버튼 */
@Composable
private fun FavButton(
    text: String,
    icon: ImageVector? = null,
    textColor: Color = Soft.Accent,
    enabled: Boolean = true,
    onClick: () -> Unit,
) {
    val interaction = remember { MutableInteractionSource() }
    val pressed by interaction.collectIsPressedAsState()
    val press by animateFloatAsState(if (pressed) 1f else 0f, tween(110), label = "favPress")
    Row(
        Modifier
            .height(36.dp)
            .softPressable(FavPill) { press }
            .clickable(interactionSource = interaction, indication = null, enabled = enabled, onClick = onClick)
            .padding(horizontal = 14.dp),
        verticalAlignment = Alignment.CenterVertically,
    ) {
        val color = if (enabled) textColor else Soft.TextHint
        if (icon != null) {
            Icon(icon, contentDescription = null, tint = color, modifier = Modifier.size(16.dp))
            Spacer(Modifier.width(6.dp))
        }
        Text(text, color = color, fontSize = 13.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}

/** 파란 저장 버튼 */
@Composable
private fun FavPrimaryButton(text: String, enabled: Boolean, onClick: () -> Unit) {
    Box(
        Modifier
            .height(40.dp)
            .softRaised(FavPill)
            .clip(FavPill)
            .background(Soft.Accent.copy(alpha = if (enabled) 1f else 0.45f))
            .clickable(enabled = enabled, onClick = onClick)
            .padding(horizontal = 22.dp),
        contentAlignment = Alignment.Center,
    ) {
        Text(text, color = Color.White, fontSize = 14.sp, fontWeight = FontWeight.SemiBold, maxLines = 1)
    }
}
