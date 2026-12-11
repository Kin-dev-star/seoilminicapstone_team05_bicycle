# 자전거 안전예방 지도 (BicycleSafety)

서일대학교 소프트웨어공학과 미니캡스톤 **5조** 프로젝트입니다.

서울시 자전거 사고 다발지역을 카카오맵에 표시하고, 자전거 경로를 안내하면서 사고 다발지역에 가까워지면 음성으로 미리 알려 주는 Android 앱과 팀 서버로 구성됩니다.

> 📘 **[v1.0 완성판 구현 설명서](BicycleSafety/docs/IMPLEMENTATION_GUIDE_v1.0.md)**: 기능, 알고리즘, 설계 이유, 서버 API, 검증 결과를 한 문서로 정리했습니다. (기준: `v1.0` 태그, 2026-12-12 · AI(Claude) 활용해 작성)

## 주요 기능

- **사고 다발지역 지도**: 도로교통공단(KOROAD) 데이터를 가공한 서울시 사고 다발지점 2,079곳 표시
- **자전거 경로 검색**: 카카오 자전거 경로 API로 출발지·도착지 검색, 사고 다발지역을 피하는 경로 비교
- **길 안내**: 회전 안내, 남은 거리·시간, 현재 속도, 경로 이탈 감지, 음성(TTS) 안내, 화면이 꺼져도 계속되는 안내
- **사고 다발지역 접근 경고**: 진행 방향 앞의 위험 지점을 미리 음성과 화면으로 알림
- **제보 게시판**: 사고·도로 파손·공사 등 위험 요소를 위치와 함께 제보하고 지도에서 확인
- **카카오 로그인 · 마이페이지**: 즐겨찾기 장소, 주행 기록과 통계, 최근 경로

## 폴더 구성

```text
.
├── BicycleSafety/          Android 앱 (Android Studio로 이 폴더를 열기)
│   ├── app/                앱 소스 (Java + Kotlin Compose)
│   ├── docs/               일정, API 연동 규격, 보안 수칙, 팀 통합 가이드, 변경 기록
│   └── tests/              정적 점검 스크립트와 Java 단위 테스트
└── server/                 팀 서버 (Java 17 + MySQL)
    ├── MainServer/         API 서버 (lib/ 에 MySQL 드라이버 포함, sql/ 에 테이블 생성문)
    └── TestClient/         서버 통신 테스트용 클라이언트
```

## 실행 방법

### Android 앱
1. `BicycleSafety/` 폴더를 한글이 없는 짧은 경로(예: `C:\BS`)에 두고 Android Studio에서 `File > Open`으로 엽니다.
2. `local.properties.example`을 참고해 `local.properties`에 SDK 경로와 카카오 키를 넣습니다.
3. Gradle Sync 후 실행합니다.

자세한 내용은 [`BicycleSafety/README.md`](BicycleSafety/README.md)를 보세요.

### 서버
1. `server/MainServer/server.properties.example`을 복사해 `server.properties`를 만들고 DB 계정과 카카오 앱 ID를 넣습니다.
2. MySQL을 실행한 뒤 `run_server.bat`을 더블클릭하거나 Eclipse에서 `com.server.Main`을 실행합니다.

자세한 내용은 [`server/MainServer/README_SERVER_KAKAO_AUTH.md`](server/MainServer/README_SERVER_KAKAO_AUTH.md)를 보세요.

## 기술 스택

| 구분 | 사용 기술 |
|---|---|
| 앱 | Android (minSdk 26), Java, Kotlin, Jetpack Compose |
| 지도·경로 | Kakao Map SDK, 카카오 로컬·자전거 길찾기 REST API |
| 로그인 | Kakao SDK (카카오 로그인), 서버 토큰 검증 |
| 서버 | Java 17, MySQL 8 |
| 데이터 | 도로교통공단 자전거 사고 다발지역 데이터 |

## 키와 비밀번호 관리

카카오 키는 `BicycleSafety/local.properties`, DB 비밀번호는 `server/MainServer/server.properties`에만 넣습니다. 두 파일 모두 `.gitignore`에 들어 있으니 **GitHub에 올리지 마세요.** 한 번이라도 올라간 키는 재발급해야 합니다.
