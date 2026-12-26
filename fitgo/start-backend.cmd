@echo off
chcp 65001 >nul
title FitGo Backend (8080)
cd /d "%~dp0fitgo-backend"
if exist "target\fitgo-backend-0.1.0-SNAPSHOT.jar" (
  echo [FitGo] 使用已打包 jar 启动，端口 8080 ...
  java -Dfile.encoding=UTF-8 -jar "target\fitgo-backend-0.1.0-SNAPSHOT.jar"
) else (
  echo [FitGo] 未找到 jar，改用 mvn spring-boot:run ...
  call mvn spring-boot:run || goto :fail
)
goto :eof

:fail
echo [FitGo] 启动失败：请确认 JDK 17 与 Maven 已安装（java -version / mvn -v）
pause
