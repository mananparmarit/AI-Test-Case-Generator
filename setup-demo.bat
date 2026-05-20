@echo off
REM =============================================================
REM  SETUP: Run this ONCE before the demo
REM  This creates a git repo in demo-project and commits the
REM  initial code (with methods commented out).
REM =============================================================

echo.
echo ============================================
echo   Setting up Demo Project
echo ============================================
echo.

cd demo-project

REM Clean old git repo if exists
if exist ".git" (
    rmdir /s /q .git >nul 2>&1
)

REM Clean old generated tests
if exist "src\test" (
    rmdir /s /q src\test >nul 2>&1
)

REM Initialize fresh git repo
git init
git add .
git commit -m "Initial commit: base services with commented-out methods"

echo.
echo ============================================
echo   Setup Complete!
echo ============================================
echo.
echo   Next steps:
echo   1. Open demo-project\src\main\java\com\example\service\
echo   2. Uncomment the methods marked with "DEMO: Uncomment"
echo   3. Save the files
echo   4. Run: run-demo.bat
echo.

cd ..
pause
