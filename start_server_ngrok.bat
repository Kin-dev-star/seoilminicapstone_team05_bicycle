@echo off
rem ============================================================
rem  BicycleSafety 서버 + ngrok 다시 켜기 (Windows)
rem  1) 서버 창 (server\MainServer\run_server.bat)
rem  2) 서버가 응답하면 ngrok 창 (고정 도메인 -> 8088)
rem  두 창은 닫지 말고 켜 두세요. 끌 때는 각 창에서 Ctrl+C.
rem ============================================================
chcp 65001 > nul
cd /d "%~dp0"

set "NGROK_DOMAIN=overcome-unfounded-expansion.ngrok-free.dev"
set "HEALTH=http://127.0.0.1:8088/api/health"

rem 이미 서버가 켜져 있으면 서버 창은 띄우지 않음 (포트 8088 중복 방지)
curl -s -m 3 %HEALTH% | findstr /c:"\"ok\":true" > nul
if errorlevel 1 (
  echo [1/2] 서버 창을 띄웁니다...
  start "server" cmd /k "cd /d "%~dp0server\MainServer" && call run_server.bat"
) else (
  echo [1/2] 서버가 이미 켜져 있습니다.
)

rem 서버가 응답할 때까지 최대 90초 기다림 (처음엔 컴파일 때문에 30초쯤 걸림)
set /a WAIT=0
:wait_server
curl -s -m 3 %HEALTH% | findstr /c:"\"ok\":true" > nul
if not errorlevel 1 goto server_ok
set /a WAIT+=3
if %WAIT% geq 90 (
  echo [오류] 90초 안에 서버가 응답하지 않습니다. 서버 창의 오류를 확인하세요.
  pause
  exit /b 1
)
timeout /t 3 /nobreak > nul
goto wait_server

:server_ok
echo       서버 응답 확인: %HEALTH%

rem ngrok: PATH 에 없으면 winget 설치 위치에서 찾음
set "NGROK=ngrok"
where ngrok > nul 2> nul
if errorlevel 1 set "NGROK=%LOCALAPPDATA%\Microsoft\WinGet\Packages\Ngrok.Ngrok_Microsoft.Winget.Source_8wekyb3d8bbwe\ngrok.exe"

echo [2/2] ngrok 창을 띄웁니다: https://%NGROK_DOMAIN%
start "ngrok" cmd /k ""%NGROK%" http --url=%NGROK_DOMAIN% 8088"

echo.
echo 확인: https://%NGROK_DOMAIN%/api/health  (브라우저 경고가 나오면 Visit Site)
pause
