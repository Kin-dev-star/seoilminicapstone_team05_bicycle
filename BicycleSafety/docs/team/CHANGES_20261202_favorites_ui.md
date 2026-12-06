# 2026-12-02 UI 수정: 원통 메뉴 · 동그란 버튼 밝은 그림자 · 집/회사 즐겨찾기 · 알림/라이딩 모드 삭제

UI 파일만 고쳤습니다 (`MainActivity.java` · `BikeUiBridge.kt` · data 패키지는 그대로).
이 `ui` 폴더로 프로젝트의 `app/src/main/java/com/example/app/ui` 를 바꾸면 됩니다 (이 문서는 빼도 됨).

## 1. 원통 메뉴 · 동그란 버튼: 왼쪽·위 밝은 그림자 제거 (밝은 · 블랙 테마 모두)
- 지도 위에 떠 있는 원통 메뉴 막대에 밝은 그림자 번짐이 보이던 것: 오른쪽 아래 어두운 그림자만 그림
- 막대를 눌러 화면이 커지는 동안의 그림자, 원통 메뉴 위 동그란 버튼 2개(모아보기 · 현재 위치)도 같게
- 고친 곳: `theme/Soft.kt` `SoftShadow.drawRaised(..., highlight)` · `Modifier.softPressable(shape, highlight) { }`
  (둘 다 기본값은 하얀 그림자 있음이라 다른 화면은 그대로),
  `main/MainScreen.kt` `DrumBar` · 페이지 열림 그림자 · `OverviewButton` · `MyLocationButton` (`highlight = false`)

## 2. 집 · 회사 즐겨찾기 등록 · 수정 · 삭제
- 새 파일 `main/FavoriteScreen.kt` (팀 가이드대로 새 파일 + `MainScreen.kt` 연결 한 줄씩)
- 경로 설정 창 '즐겨찾기' 타일 (`FavoriteTiles`)
  - 등록 전: 타일을 누르면 등록 창
  - 등록 후: 타일을 누르면 도착지 칸에 들어감 (저장한 좌표 그대로) → '경로 찾기'
  - 연필 버튼: 수정 창 (다른 장소로 바꾸기 · 삭제)
- 마이페이지 '즐겨찾는 장소' 카드 (`FavoritePlacesCard`): 집 · 회사 줄마다 등록 / 수정 · 삭제
- 등록 · 수정 창: 장소 이름이나 주소 검색 (`KakaoRouteRepository.searchPlacesCombined`, 0.35초 멈추면 검색),
  마이크로 말해서 검색 (`rememberVoiceSearch`), '지금 있는 곳으로' (제보와 같은 `fetchCurrentLocation` + `reverseGeocode`)
- 삭제는 확인 창을 한 번 거침
- 저장소: `AppRepositories.favorites(context)` 의 `list` · `save` · `delete` 그대로 사용
  (서버 연결 전엔 휴대폰 저장, `USE_SERVER_FOR_FAVORITES = true` 면 서버. HOME/WORK 는 하나씩만 유지, 수정해도 id 유지)
- 검색칸은 새 `BasicTextField(TextFieldState)` 사용

## 3. 삭제
- 마이페이지 '알림' 줄 (섹션 이름 '내 정보' → '즐겨찾는 장소')
- 설정 '라이딩 모드' 줄
- 안 쓰게 된 `MenuRow` · 자리표시 `FavoriteTile` · import 2개 정리

## 검사
- `tests/check_favorites_drum_shadow.py` 14개 추가
- `tests/check_navigation_search_compact.py` 의 '집·회사 즐겨찾기 UI 유지' 조건을 새 타일 연결로 바꿈 (예전 자리표시 코드를 찾던 조건)
- Android 빌드 (assembleDebug) 와 Robolectric 화면 테스트로 확인:
  등록 → 타일 누르면 도착지 → 수정 (같은 id) → 삭제, 마이페이지 등록 · 삭제, 블랙 테마, 알림 · 라이딩 모드 없음
- 실기기 확인 필요: 카카오 장소 검색 · 음성 검색 · '지금 있는 곳으로' (위치 권한), 밝은 테마 지도 위 원통 메뉴
