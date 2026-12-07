# 2026-12-07 Python 설치 · 정적 검사 17개 실행

1. **한 줄 요약**: Python 3.12.10을 설치하고 `tests/check_*.py` 17개를 처음 전부 돌림. 16개는 통과했고, 1개(`check_sources.py`)는 작업 폴더라서 생기는 정상적인 실패.

2. **바꾼 것**
| 대상 | 무엇을 | 왜 |
|---|---|---|
| PC | Python 3.12.10 (winget, 사용자 범위, PSF-2.0 라이선스는 사용자 승인 후 수락) | 정적 검사 실행 |
| `CLAUDE.md` | 4장 Python 상태, 5장 a 완료 | 기록 |
| 코드·검사 파일 | 바꾼 것 없음 | |

3. **확인한 것** (실행함)
| 검사 | 결과 |
|---|---|
| check_background_safety_login | 24 통과 |
| check_fused_location | 9 통과 |
| check_hazard_ahead | 10 통과 |
| check_lockscreen_simulation | 10 통과 |
| check_mypage_records | 9 통과 |
| check_nav_ui_recent_routes | 15 통과 |
| check_navigation_search_compact | 11 통과 |
| check_report_on_map | 8 통과 |
| check_reroute | 11 통과 |
| check_ride_summary_settings | 13 통과 |
| check_route_flow | 10 통과 |
| check_route_sanity | 10 통과 |
| check_route_style_arrow_color | 11 통과 |
| **check_sources** | **실패**: 12번째 줄 "공유 ZIP에는 local.properties가 없어야 함" |
| check_startup_zoom | 7 통과 |
| check_team_merge_20261202 | 11 통과 |
| check_voice_font_rotation_report | 13 통과 |

- `check_sources.py` 실패 원인: 이 검사는 팀원에게 보내는 **ZIP용**이라 키 파일이 없어야 통과함. 작업 폴더에는 빌드에 필요한 `local.properties`가 있으므로 실패가 맞음.
  그 한 줄만 뺀 사본을 임시로 돌려서 나머지(XML 47개 파싱, 사고 지점 2,079개, ID 중복 없음, 좌표 범위, 중복 소스 없음)는 통과 확인. 사본은 실행 후 지움, 원본은 그대로

4. **실기기에서 볼 것**: 없음 (정적 검사)

5. **남은 문제·주의할 점**: 작업 폴더에서는 `check_sources.py`가 항상 실패로 보임. ZIP을 만들 때는 압축을 푼 폴더에서 돌려야 의미가 있음

6. **결정이 필요한 것**: 없음 (제안: 작업 폴더에서는 키 파일 검사를 "건너뜀"으로 표시하도록 검사를 고칠 수 있음)

7. **되돌리는 법**: Python 제거는 `winget uninstall Python.Python.3.12`. 기록은 이 커밋 `git revert`

8. **다음 단계**: 서버 꺼져도 로그인 버티기 계획 승인 → 진행
