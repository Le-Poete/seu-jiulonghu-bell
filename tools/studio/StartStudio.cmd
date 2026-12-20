@echo off
setlocal
chcp 65001 >nul
cd /d "%~dp0"
if errorlevel 1 exit /b 1
set "PYTHONUTF8=1"
set "STUDIO_PY=%APPDATA%\uv\python\cpython-3.12.13-windows-x86_64-none\python.exe"
if exist "%STUDIO_PY%" (
  "%STUDIO_PY%" -B studio_server.py run
) else (
  py -3 -B studio_server.py run
)
if errorlevel 1 (
  echo.
  echo Please review the message above and the server logs before trying again.
  pause
  exit /b 1
)
