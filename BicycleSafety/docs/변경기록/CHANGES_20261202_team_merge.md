# 2026-12-02 팀원 작업 통합 (즐겨찾기 UI · 지도 축소 시 경고 원)

## 1. 즐겨찾기 UI · 원통 메뉴 그림자 (UI/UX 담당) — 그대로 반영
- 원본 설명: `docs/team/CHANGES_20261202_favorites_ui.md`
- 새 파일 `FavoriteScreen.kt`, 수정 `MainScreen.kt`·`theme/Soft.kt`
- 확인한 것: 저장은 `AppRepositories.favorites()`(서버 스위치만 켜면 서버 저장), 집·회사 1개씩, 삭제 확인 창,
  위치 권한은 '지금 있는 곳으로'를 누를 때만 요청, 기존 버튼 그림자는 기본값 그대로(지도 위 버튼만 변경), 이름 겹침 없음
- 마이페이지 '알림', 설정 '라이딩 모드' 삭제 포함
- 검사 조건 1개(`check_navigation_search_compact.py`의 옛 즐겨찾기 자리표시)를 새 연결로 바꿈

## 2. 지도 축소 시 경고 원 (김지우) — 반영 + 2곳 보완
김지우 작업 그대로: 지도 13레벨 이하로 축소하면 경고 원(150m)을 숨기고 빨간 점만, 다시 확대하면 원 복원 /
겹치는 경고 원을 하나의 외곽선으로 합쳐 겹침 얼룩 제거.

보완 1 — 그리는 함수 (빌드 오류 방지)
- 합친 외곽선은 실제 위경도 꼭짓점인데 `DotPoints.fromPoints(위경도 배열)`로 그리고 있었음
- 카카오 공식 문서: DotPoints는 기준점에서의 x·y 좌표용, 위경도 꼭짓점은 MapPoints
- `PolygonOptions.from(MapPoints.fromLatLng(outline), PolygonStylesSet.from(style))` 로 변경

보완 2 — 묶음 크기 제한 (위험 범위가 과장되지 않게)
- 겹침이 사슬처럼 이어지면 한 묶음이 1~1.5km로 커지고, 볼록 외곽선이 사고 지점이 없는 안쪽까지 진하게 칠함
- 실데이터 측정: 잠실역 주변 한 묶음 23지점·지름 1.47km, 칠해진 면적이 실제 원들의 1.7배 (중랑 면목 1.5배)
- 한 묶음의 지름을 450m 이하로 제한 → 칠해진 면적이 실제 대비 약 1.1~1.2배
- 계산을 새 파일 `WarningZoneShapes.java`(안드로이드 의존성 없음)로 옮기고 실데이터 테스트 23개 (`tests/TestWarningZoneShapes.java`)

참고: 빨간 점 자체 크기는 바뀌지 않음 (원 표시만 줌에 따라 바뀜)

## 검사
- 정적 검사 15종 모두 통과 (새 `check_team_merge_20261202.py` 11개)
- 단위 테스트 171개 통과 (경로 55, GPS 22, 검색 23, 경고 원 23, 위험 구간 안내 25, 주행 기록 23)
- Android 빌드와 실기기 확인 필요: 축소·확대 시 원 숨김/복원, 겹친 원 모양, 즐겨찾기 등록→도착지→수정→삭제

## 추가 (12/02 오후) 로딩 중 지도 미리 불러오기 — 김지우 패치 적용

- 패치: `map_preload_during_loading.patch` (BikeApp.kt, BikeUiBridge.kt, MainActivity.java, tests/check_startup_zoom.py)
- 메인 화면(카카오맵)을 앱 시작부터 로딩 화면 **아래**에 만들어 두고, 로딩 애니메이션이 도는 동안 지도를 미리 시작합니다.
- 로딩 화면은 (최소 1.5초) + (지도 준비 완료)를 기다린 뒤 걷힙니다. 지도가 8초 안에 준비되지 않거나 실패하면 그냥 넘어갑니다.
- 지도 시작이 안전 안내 확인을 더 이상 기다리지 않습니다. 안전 안내 팝업이 화면 전체를 막고 있어서 확인 전에는 지도를 만질 수 없는 점은 같습니다.
- 확인한 것: 패치가 충돌 없이 적용됨 / BikeLoadingScreen에 modifier 인자가 이미 있음 / 로딩 배경이 불투명해서 지도가 비치지 않음 / 메인 화면이 미리 만들어져도 스스로 팝업을 띄우는 부분 없음 / 정적 검사 14개 통과
- 실기기에서 볼 것: 로딩 → 지도 전환 시 검은 화면이 없는지, 로딩 중 자전거 애니메이션이 끊기지 않는지
- 함께 포함: 서버 요청에 `ngrok-skip-browser-warning` 헤더 (ApiClient.java, RiskDataRepository.java)

## 추가 (12/02 오후) 경로선 구분 + 안내 화살표 색상 설정

피드백: "안내 경로 파란 선과 지도에 원래 있는 파란 선(자전거도로 등)이 구분이 어렵다"

- **경로선 모양** (MainActivity `showRouteOnMap`): 굵기 11 → 14, 흰 테두리 2 → **진한 남색 테두리 3**. 색(파랑)은 그대로.
  지도 기본 선들은 얇고 테두리가 없어서 두꺼운 테두리 선이 확실히 구분됨. 값은 `ROUTE_LINE_WIDTH`, `ROUTE_LINE_STROKE_WIDTH` 상수.
- **안내 화살표 색상** (설정 > 주행 > 안내 화살표 색상): 파랑(기본)·초록·주황·보라·분홍·남색 6가지.
  - 새 파일 `NavArrowColors.java` (색 목록), 이미지 `res/drawable-nodpi/ic_nav_arrow_<색>_zNN.png` 40개 (원래 화살표를 색만 바꿔 생성, 흰 테두리·반투명 원 그대로)
  - 기존과 똑같이 리소스 ID로 라벨 스타일을 만들어서 카카오맵 쪽 새 API를 쓰지 않음
  - 안내 중에 바꾸면 화살표 색이 바로 바뀜. 빨간색은 사고 다발 구간 표시와 헷갈려서 뺌
  - `AppPrefs.NAV_ARROW_COLOR` (문자열), 모르는 값이면 파랑
- 검사: `tests/check_route_style_arrow_color.py` 추가, `check_route_flow.py`·`check_nav_ui_recent_routes.py`는 화살표 목록 위치 변경 반영
