@echo off
echo ==========================================
echo 실시간 강의 피드백 시스템 시작
echo ==========================================
echo.

REM Java 버전 확인
where java >nul 2>nul
if %ERRORLEVEL% NEQ 0 (
    echo ❌ Java가 설치되어 있지 않습니다.
    echo Java 11 이상을 설치해주세요.
    pause
    exit /b 1
)

echo ✅ Java 버전:
java -version
echo.

REM Maven 확인 및 실행
if exist "mvnw.cmd" (
    echo 📦 Maven Wrapper를 사용합니다...
    call mvnw.cmd clean spring-boot:run
) else if exist "mvnw" (
    echo 📦 Maven Wrapper를 사용합니다...
    call mvnw clean spring-boot:run
) else (
    where mvn >nul 2>nul
    if %ERRORLEVEL% EQU 0 (
        echo 📦 시스템 Maven을 사용합니다...
        call mvn clean spring-boot:run
    ) else (
        echo ❌ Maven이 설치되어 있지 않습니다.
        pause
        exit /b 1
    )
)

pause
