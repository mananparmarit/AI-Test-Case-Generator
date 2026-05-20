@echo off
REM =============================================================
REM Install AI Test Generator Git Hooks (Windows)
REM Run this script once in any Java project to enable auto
REM test generation on every commit.
REM =============================================================

echo === Installing AI Test Generator Hooks ===
echo.

REM Check if inside a git repo
git rev-parse --show-toplevel >nul 2>&1
if errorlevel 1 (
    echo Error: Not a git repository. Run this from inside a git project.
    exit /b 1
)

for /f "delims=" %%i in ('git rev-parse --show-toplevel') do set PROJECT_ROOT=%%i

set HOOK_DIR=%PROJECT_ROOT%\.git\hooks
set SCRIPT_DIR=%~dp0

copy /Y "%SCRIPT_DIR%pre-commit" "%HOOK_DIR%\pre-commit" >nul
echo Pre-commit hook installed at: %HOOK_DIR%\pre-commit
echo.
echo Setup complete!
echo Test generation will run automatically on every 'git commit'.
echo.
echo To skip: git commit --no-verify
echo.
