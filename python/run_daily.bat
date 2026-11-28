@echo off
chcp 65001 >nul
cd /d "%~dp0"

rem 在这里填写学号和密码（也可以改用系统环境变量 LYUN_USERNAME / LYUN_PASSWORD）
set "LYUN_USERNAME="
set "LYUN_PASSWORD="

if "%LYUN_USERNAME%"=="" (
  echo 请先在 run_daily.bat 里填写 LYUN_USERNAME / LYUN_PASSWORD，
  echo 或设置同名环境变量后重试。
  exit /b 1
)

python lyun_schedule.py --output "%~dp0schedule.json" >> "%~dp0sync.log" 2>&1
