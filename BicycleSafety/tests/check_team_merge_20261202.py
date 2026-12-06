"""12/2 팀원 작업 통합 정적 검사: 즐겨찾기 UI · 원통 메뉴 그림자 · 지도 축소 시 경고 원."""
import pathlib
root = pathlib.Path(__file__).resolve().parents[1]
ui = root / 'app/src/main/java/com/example/app/ui'
J = root / 'app/src/main/java/com/example/bicyclesafety'
screen = (ui / 'main/MainScreen.kt').read_text(encoding='utf-8')
fav = (ui / 'main/FavoriteScreen.kt').read_text(encoding='utf-8')
soft = (ui / 'theme/Soft.kt').read_text(encoding='utf-8')
main = (J / 'MainActivity.java').read_text(encoding='utf-8')
zones = (J / 'WarningZoneShapes.java').read_text(encoding='utf-8')
checks = {
    '즐겨찾기 저장소 사용': 'AppRepositories.favorites(context)' in fav and '.save(draft' in fav and '.delete(old.id' in fav,
    '집·회사 타입': 'FavoritePlace.TYPE_HOME' in fav and 'FavoritePlace.TYPE_WORK' in fav,
    '경로 설정 타일 연결': 'FavoriteTiles(onPick = { place -> onPlaceSelected(1, place) })' in screen,
    '마이페이지 카드 연결': 'FavoritePlacesCard()' in screen,
    '삭제 확인 창': 'private fun DeleteFavoriteDialog(' in fav,
    '음성 검색·현재 위치': 'rememberVoiceSearch("등록할 장소를 말씀하세요")' in fav and 'fetchCurrentLocation(context)' in fav,
    '알림·라이딩 모드 삭제': 'MenuRow("알림"' not in screen and '라이딩 모드' not in screen,
    '밝은 그림자 끄기 옵션(기본값 유지)': 'highlight: () -> Boolean = { true }' in soft and 'highlight: Boolean = true' in soft,
    '축소 시 경고 원 숨김': 'HIDE_ZONES_AT_OR_BELOW_ZOOM = 13' in main and 'setOnCameraMoveEndListener' in main,
    '겹친 원 합치기(위경도 꼭짓점은 MapPoints)': 'MapPoints.fromLatLng(outline)' in main and 'DotPoints.fromPoints' not in main,
    '묶음 지름 450m 제한': 'MAX_GROUP_DIAMETER_METERS = 450.0' in zones and 'WarningZoneShapes.group(lat, lng)' in main,
}
for name, ok in checks.items():
    if not ok:
        raise AssertionError('FAIL: ' + name)
print(f'PASS: {len(checks)} team merge checks')
