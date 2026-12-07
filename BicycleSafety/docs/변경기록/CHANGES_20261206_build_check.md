# 2026-12-06 빌드 확인 (노트북 Local 세션)

## 무엇을
- 12/02 변경분(로딩 패치, 안내 화살표 색상, 경로선 굵기/테두리)을 포함한 상태로 처음 실제 빌드.
- 코드 수정은 없음.

## 결과
- `gradlew.bat assembleDebug` → **BUILD SUCCESSFUL** (약 2분 14초)
  - 결과물: `app/build/outputs/apk/debug/app-debug.apk` (약 50MB)
  - JDK: Android Studio 내장 `C:\Program Files\Android\Android Studio\jbr` (PC에 별도 java 없음 → `JAVA_HOME`을 이 경로로 지정해서 실행)
- 컴파일 경고 2개 (동작에는 영향 없음, 지금은 그대로 둠)
  - `ui/main/ReportSupport.kt:102` 불필요한 `!!`
  - `ui/theme/Soft.kt:180` `asFrameworkPaint()` deprecated
- Java 단위 테스트 6개 전부 통과
  - HazardAheadGuide 25, NavigationGpsGuard 22, RideSummary 23, SafetyRoutePlanner 55, SearchRanking 23, WarningZoneShapes 23
  - 실행 방법: `javac -cp <SDK>/platforms/android-37.0/android.jar -sourcepath app/src/main/java tests/TestX.java`
    → `java -cp <출력폴더>;<android.jar> [com.example.bicyclesafety.]TestX`
    (package 선언 있는 4개는 패키지 이름 붙여 실행, SearchRanking은 실행 때도 android.jar 필요)

## 못 한 것
- `tests/check_*.py` 15개: 이 노트북에 Python이 설치되어 있지 않아 실행 못 함 (스토어 바로가기만 있음).
  Python 설치 후 다시 실행 필요.

## 실기기에서 볼 것
- 로딩 → 지도 전환 시 검은 화면 없는지
- 경로선이 지도 기본 파란 선과 구분되는지
- 설정 > 주행 > 안내 화살표 색상 6가지가 실제로 바뀌는지
