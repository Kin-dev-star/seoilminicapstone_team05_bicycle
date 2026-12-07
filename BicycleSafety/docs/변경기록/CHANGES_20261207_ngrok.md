# 2026-12-07 ngrok 고정 도메인으로 서버 연결 (CLAUDE.md 5장 3번)

1. **한 줄 요약**: 팀 서버를 ngrok 고정 도메인 `https://overcome-unfounded-expansion.ngrok-free.dev`로 외부에 열고, 앱 서버 주소를 이 주소로 바꿔 빌드함. 다시 켜는 `start_server_ngrok.bat`을 만듦.

2. **바꾼 것**
| 파일 | 무엇을 | 왜 |
|---|---|---|
| `local.properties` (커밋 안 됨) | `TEAM_API_BASE_URL` 한 줄만 https ngrok 주소로 (13줄 중 1줄, 내용 출력 안 함) | 다른 사람 폰·LTE에서도 서버 접속 (팀 프로젝트 원칙: 배포는 ngrok 주소) |
| `start_server_ngrok.bat` (새 파일, 저장소 맨 위) | 서버 창 → health 응답 확인(최대 90초) → ngrok 창. 서버가 이미 켜져 있으면 서버 창은 건너뜀 | 다음에 한 번에 다시 켜기 |
| ngrok (PC에 설치) | `winget install Ngrok.Ngrok` → `ngrok update`로 3.39.13 | winget 패키지에 든 3.3.1은 무료 계정 최소 버전(3.30.0) 미만이라 `ERR_NGROK_121`로 접속 거부 |
| `CLAUDE.md` 4장·5장 | 서버 주소 = ngrok 고정 도메인, 서버·ngrok은 새 창 2개 | 사용자 요청 |

- 처음 `winget install ngrok.ngrok`(소문자)은 패키지를 못 찾았고, 이때 `--accept-source-agreements` 옵션 때문에 MS Store 원본 약관이 자동 수락됨
- authtoken은 사용자가 직접 등록. 토큰 내용은 보거나 출력하지 않고, "authtoken 줄 있음"과 `ngrok config check` 결과만 확인

3. **확인한 것**
- 실행함: 서버 8088 `/api/health` 200 `{"ok":true}`
- 실행함: `ngrok config check` → 설정 파일 정상, authtoken 있음
- 실행함: 새 창 ngrok 터널 `https://overcome-unfounded-expansion.ngrok-free.dev -> http://localhost:8088` (4040 상태 API)
- 실행함: `ngrok-skip-browser-warning: 1` 헤더를 붙여 https `/api/health` 200 ok, `/api/hazards` 200 **2,079건**
- 실행함: `assembleDebug` 성공, 앱 설정에 https 주소 들어감·집 IP(192.168.) 없음
- 실행함: bat의 서버 응답 확인 줄과 ngrok 경로 찾기만 따로 실행해서 정상. **bat 전체는 실행 안 함** (서버·ngrok이 이미 켜져 있어 ngrok 창이 하나 더 뜨면 충돌)
- 확인 못 함: 폰 설치 (USB 미연결), LTE에서 로그인·사고 자료, 다른 기종

4. **실기기에서 볼 것**
- 폰 와이파이 끄고 LTE로 앱 실행 → 사고 지점 표시, 카카오 로그인, 마이페이지
- 서버 창을 끈 상태에서도 앱이 튕기지 않고 내장 사고 자료로 동작하는지

5. **남은 문제·주의할 점**
- 지금 켜진 서버는 Claude 세션 백그라운드에서 켠 것이라 세션이 끝나면 꺼짐 → 그때 `start_server_ngrok.bat` 실행
- 노트북이 꺼지거나 잠들면 서버·ngrok도 멈춤 → 발표·배포 중에는 노트북을 켜 두고 절전 끄기
- 이 주소로 빌드한 APK에는 카카오 키가 들어 있으므로 반 안에서만 공유
- MainActivity에 재탐색 로그 일부가 커밋 안 된 채 들어 있음 (12/06 로그 작업을 중간에 멈춤). 이번 빌드에 포함됨. 동작 변화 없음
- authtoken이 대화에 노출되었음 → ngrok 대시보드에서 재발급 권장 (재발급하면 `ngrok config add-authtoken 새토큰` 다시)

6. **결정이 필요한 것**: 재탐색 로그 작업을 마저 할지 (남은 것: "새 경로" 결과 로그, 시뮬레이션 이탈 시작 로그)

7. **되돌리는 법**
- 앱 주소: `local.properties`의 그 한 줄을 `http://192.168.45.129:8088`로 (깃에 없음) 후 다시 빌드
- bat·기록: 이 기록이 들어간 커밋을 `git revert`
- ngrok 제거: `winget uninstall Ngrok.Ngrok`

8. **다음 단계**: 폰 USB 연결 → 설치 → 와이파이 끄고 LTE로 로그인 확인
