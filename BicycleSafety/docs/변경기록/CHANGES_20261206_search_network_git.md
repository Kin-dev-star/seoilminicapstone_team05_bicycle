# 2026-12-06 검색창 지우기 버튼 · 새 네트워크 서버 주소 · 로컬 깃 저장소

1. **한 줄 요약**: 경로 설정 검색창에 글자가 있을 때만 보이는 X(전체 지우기) 버튼을 넣고, 이사한 집 와이파이에 맞춰 서버 주소를 바꿔 폰에 설치했고, 폴더를 로컬 깃 저장소로 만들어 첫 커밋을 함.

2. **바꾼 것**
| 파일 | 무엇을 | 왜 |
|---|---|---|
| `app/.../ui/main/MainScreen.kt` (`RouteField`) | 출발·도착 칸에 글자가 있을 때만 X 아이콘, 누르면 빈칸 | 사용자 요청. 빈칸으로 바꾸기만 하므로 출발칸은 기존처럼 '내 위치'로 돌아감 |
| `local.properties` (커밋 안 됨) | `TEAM_API_BASE_URL` 한 줄만 `http://192.168.45.129:8088` | 이사 후 노트북 Wi-Fi 주소가 바뀜. 13줄 중 1줄만 바뀐 것 확인, 내용은 출력 안 함 |
| `.gitignore` (새 파일, 저장소 맨 위) | 키 파일, 빌드·IDE 폴더, `backup_*`, `.claude/settings.local.json`, `.metadata/` 제외 | 키·빌드 결과가 커밋되지 않게 |
| 깃 저장소 (새로) | `git init` → 첫 커밋 `0a28338`(master) → 작업 브랜치 `work-20261206` | 앞으로 작업마다 커밋해서 되돌리기 쉽게 |

- 요청 목록에 없던 제외 항목 2개를 더함: `eclipse-project/.metadata/`(이클립스 캐시 107개, 36MB 파일 포함), `.claude/settings.local.json`(이 PC 전용 Claude 권한 설정)

3. **확인한 것**
- 실행함: Wi-Fi IPv4 `192.168.45.129` (어댑터 "Wi-Fi", 집 와이파이)
- 실행함: 네트워크 프로필 = **공용(Public)**
- 실행함: 방화벽에 8088 포트 규칙 **없음**. Android Studio의 `java.exe`(서버를 켤 때 `run_server.bat`이 쓰는 Java)는 **공용 프로필에서만** 들어오는 연결 허용 규칙이 있음
- 실행함: 사고 자료도 `TEAM_API_BASE_URL + /api/hazards`를 쓰는 것 확인 (`TEAM_HAZARD_API_URL`은 비어 있음) → 한 줄만 바꾸면 둘 다 새 주소
- 실행함: 빌드 성공, 만들어진 앱 설정에 새 주소 있음·옛 주소 없음 확인, 폰 설치 (15:56:24)
- 실행함: 커밋 전 검사 — 키·빌드·백업·캐시 파일 0개, `git status --ignored`에서 `local.properties`·`server.properties`가 무시 목록(!!)에 있음,
  카카오 키 2개·DB 비밀번호·kakao.appId 값이 커밋 대상 파일 어디에도 없음 (값은 출력 안 함)
- 확인 못 함: 폰에서 X 버튼 동작, 서버 접속 (서버 아직 안 켬)
- 확인 못 함: Python 정적 검사 (Python 없음). Java 테스트는 이번에 바꾼 화면 코드와 관련 없어 다시 안 돌림

4. **실기기에서 볼 것**
- 경로 설정: 빈 칸에는 X가 없고, 한 글자라도 쓰면 마이크 왼쪽에 X → 누르면 지워짐
- 출발칸 X → '현재 위치'로 돌아가는지

5. **남은 문제·주의할 점**
- 와이파이가 **공용**이라 다른 기기에서 노트북으로 들어오는 연결이 막히기 쉬움. 지금은 Android Studio Java가 공용에서 허용돼 있어 될 수도 있지만, **개인**으로 바꾸면 그 규칙이 안 맞아 막힘 → 아래 규칙 필요
- 공유기를 껐다 켜면 노트북 주소(192.168.45.129)가 바뀔 수 있음 → 그때 이 줄을 다시 바꾸고 다시 빌드
- 커밋에 1MB 넘는 파일 7개 포함 (로고 PNG 2개, MySQL·protobuf jar 2쌍, 서버 `src/res/output.txt` 2.2MB). 깃허브 제한(100MB)보다 작아서 문제는 없음
- 같은 jar가 `eclipse-project/MainServer/lib/`와 `eclipse-project/external libraries/`에 두 번 있음 (정리는 서버 담당과 상의, 이번엔 손대지 않음)

6. **결정이 필요한 것**
- 와이파이를 개인으로 바꾸고 8088 규칙을 만들지 (관리자 PowerShell, 직접 실행):
  - `Set-NetConnectionProfile -InterfaceAlias "Wi-Fi" -NetworkCategory Private`
    (또는 설정 > 네트워크 및 인터넷 > Wi-Fi > 집 와이파이 > 네트워크 프로필 유형 > 개인)
  - `New-NetFirewallRule -DisplayName "BicycleSafety server 8088 (Private)" -Direction Inbound -Protocol TCP -LocalPort 8088 -Action Allow -Profile Private`

7. **되돌리는 법**
- 검색창 X: 첫 커밋 `0a28338`에 함께 들어가 있어 커밋 하나만 되돌릴 수는 없음 → `backup_20261206_searchclear_before/MainScreen.kt`로 덮은 뒤 커밋
- 기록(CHANGES·CLAUDE.md): 커밋 `eb6a406`
- 서버 주소: `local.properties`의 그 한 줄을 예전 주소로 (깃에 없음)
- 깃 저장소 자체: `.git` 폴더를 지우면 깃만 사라지고 파일은 그대로

8. **다음 단계**: 폰에서 X 버튼 확인 → 와이파이 개인 전환·방화벽 규칙 → 서버 실행(5장 2번)
