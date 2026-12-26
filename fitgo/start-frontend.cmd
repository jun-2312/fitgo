@echo off
chcp 65001 >nul
title FitGo Frontend (Vite 5173)
cd /d "%~dp0fitgo-frontend"
if not exist node_modules (
  echo [FitGo] node_modules 不存在，先执行 npm install ...
  call npm install || goto :fail
)
echo [FitGo] 启动前端开发服务器，浏览器打开 http://localhost:5173/
call npm run dev
goto :eof

:fail
echo [FitGo] 启动失败，请检查 Node.js 是否已安装（node -v / npm -v）
pause
