@echo off
REM =============================================================
REM  AI Test Generator - DEMO
REM  
REM  PREREQUISITE: Run setup-demo.bat ONCE first
REM  Then uncomment the methods in the demo-project Java files
REM  Then run this script
REM =============================================================

echo.
echo ============================================
echo   AI Test Generator - Live Demo
echo ============================================
echo.

SET MAVEN_PATH=D:\Dessertation\tools\apache-maven-3.9.14\bin
SET PYTHON_EXE=%LOCALAPPDATA%\Programs\Python\Python312\python.exe

REM Check JAR
if not exist "target\ai-test-generator.jar" (
    echo [BUILD] JAR not found. Building with Maven...
    if exist "%MAVEN_PATH%\mvn.cmd" (
        set "PATH=%MAVEN_PATH%;%PATH%"
    )
    call mvn clean package -q -DskipTests
    if errorlevel 1 (
        echo [ERROR] Build failed.
        exit /b 1
    )
    echo [OK] Build successful.
    echo.
)

REM Clean old generated tests
if exist "demo-project\src\test" (
    rmdir /s /q "demo-project\src\test" >nul 2>&1
)

REM Start AI service
echo [STEP 1] Starting AI Service...
if exist "%PYTHON_EXE%" (
    start /b "" "%PYTHON_EXE%" ai-service\app.py > nul 2>&1
) else (
    start /b "" python ai-service\app.py > nul 2>&1
)
timeout /t 3 /nobreak > nul

curl -s http://localhost:5000/health >nul 2>&1
if errorlevel 1 (
    echo    AI service: OFFLINE (will use built-in template)
) else (
    echo    AI service: ONLINE
)
echo.

REM Show what files changed
echo [STEP 2] Detecting code changes via Git...
echo.
cd demo-project
echo    Modified files:
git diff --name-only
echo.
cd ..

REM Run the tool
echo [STEP 3] Running AI Test Generator...
echo ================================================
echo.

java -jar target\ai-test-generator.jar --project demo-project --no-stage

echo.
echo ================================================
echo.

REM Show generated tests
echo [STEP 4] Generated test files:
echo.
if exist "demo-project\src\test\java" (
    for /r "demo-project\src\test\java" %%f in (*.java) do (
        echo ========== %%~nxf ==========
        type "%%f"
        echo.
        echo ------------------------------------------------
        echo.
    )
) else (
    echo    No tests generated. Did you uncomment the methods?
)

REM Cleanup
taskkill /f /im python.exe >nul 2>&1

echo ============================================
echo   Demo Complete!
echo ============================================
echo.
pause
