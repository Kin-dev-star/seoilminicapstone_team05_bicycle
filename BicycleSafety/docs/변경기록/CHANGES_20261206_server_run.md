# 2026-12-06 팀 서버 실행 (CLAUDE.md 5장 2번)

1. **한 줄 요약**: 노트북에서 팀 서버를 켜고, 로그인 테이블과 백엔드 테이블 3개를 DB에 준비함. 코드는 바꾸지 않음.

2. **바꾼 것**
| 대상 | 무엇을 | 왜 |
|---|---|---|
| MySQL `NKK_DATABASE` | `hazard_report`, `ride_record`, `favorite_place` 생성 (`sql/backend_tables_20261202.sql`) | 5장 2번. `IF NOT EXISTS`만 있어 여러 번 실행해도 안전, DROP 없음 |
| `eclipse-project/MainServer/out/` (깃 제외) | 서버 컴파일 결과 | 실행용 |
| 코드·설정 파일 | 바꾼 것 없음 | |

- SQL 적용은 임시 Java 도구(스크래치 폴더, 저장소 밖)가 `server.properties`를 직접 읽어 실행 → 비밀번호를 보거나 입력하지 않음

3. **확인한 것**
- 실행함: MySQL 서비스 `MySQL84` 실행 중, 3306 연결됨. `NKK_DATABASE`는 이미 있었음
- 실행함: `server.properties` 5개 항목(포트, DB 주소·계정·비밀번호, kakao.appId) 모두 값 있음 (값은 안 봄). DB 주소는 이 PC의 `NKK_DATABASE`
- 실행함: 서버 컴파일 성공, 실행 로그에 "로그인 테이블 준비 완료 (kakao_user, user_session)", "서버 시작: 포트 8088"
- 실행함: DB 테이블 = `favorite_place hazard_report kakao_user ride_record user_session`
- 실행함: `http://127.0.0.1:8088/api/health`, `http://192.168.45.129:8088/api/health` 모두 200 `{"ok":true}`
- 실행함: `/api/hazards` 200, 2,079건
- 확인 못 함: 폰에서 서버 접속 (폰 USB 미연결), 카카오 로그인 → DB 저장
- 확인한 상태: Wi-Fi 프로필이 아직 **공용**으로 나옴, 이름에 8088이 들어간 방화벽 규칙 없음

4. **실기기에서 볼 것**
- 폰 브라우저에서 `http://192.168.45.129:8088/api/health` → `{"ok":true}`
- 앱 실행 → 사고 지점이 나오는지, 카카오 로그인 후 오류 없는지

5. **남은 문제·주의할 점**
- Wi-Fi 공용 + 8088 규칙 없음. 지금은 Android Studio Java에 공용 허용 규칙이 있어 폰에서 될 수도 있음. 안 되면 관리자 PowerShell에서 개인 전환·규칙 추가 필요
- 서버는 이 세션이 켠 것이라 노트북을 끄거나 세션을 닫으면 꺼짐. 다시 켤 때는 `run_server.bat` 더블클릭
- `run_server.bat`의 한국어 주석이 PowerShell로 읽으면 깨져 보임 (실행에는 문제 없음, 손대지 않음)

6. **결정이 필요한 것**: 없음

7. **되돌리는 법**
- 테이블 3개는 비어 있음. 지우려면 MySQL에서 `DROP TABLE` (DB DROP은 물어보고 하는 규칙)
- 코드 변경 없음. 기록 커밋은 이 파일을 넣은 커밋

8. **다음 단계**: 폰에서 health·로그인 확인 → 5장 3번 ngrok
