@echo off
chcp 65001 >nul
setlocal
cd /d "%~dp0"

set "JAVA_EXE=java"
if exist "D:\tools\JAVA\JDK17\bin\java.exe" set "JAVA_EXE=D:\tools\JAVA\JDK17\bin\java.exe"

set "JAR_FILE="
if exist "%~dp0release\hengzhi-analytics.jar" set "JAR_FILE=%~dp0release\hengzhi-analytics.jar"
if not defined JAR_FILE if exist "%~dp0hengzhi-analytics.jar" set "JAR_FILE=%~dp0hengzhi-analytics.jar"
if not defined JAR_FILE if exist "%~dp0target\hengzhi-analytics.jar" set "JAR_FILE=%~dp0target\hengzhi-analytics.jar"

if not defined JAR_FILE (
  echo 未找到 hengzhi-analytics.jar，请先完成打包。
  exit /b 1
)

echo 衡知经营分析 正在启动...
echo 请在浏览器打开 http://127.0.0.1:8083
"%JAVA_EXE%" -Dfile.encoding=UTF-8 -jar "%JAR_FILE%"
endlocal
