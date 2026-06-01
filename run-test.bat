@echo off
setlocal
cd /d "%~dp0"
call compile.bat
if errorlevel 1 exit /b %errorlevel%

if not exist out_test mkdir out_test
javac -encoding UTF-8 -cp out -d out_test test\ProtocolSmokeTest.java test\ClientStackTest.java test\UiSmokeTest.java
if errorlevel 1 exit /b %errorlevel%

echo.
echo === UiSmokeTest (khong can server) ===
java -cp "out;out_test" UiSmokeTest

echo Khoi dong server kiem thu...
start "Caro Test Server" java -cp "out;lib\mssql-jdbc.jar" com.dmx.caro.server.GameServer
rem Cho server mo cong (~3 giay)
ping -n 4 127.0.0.1 >nul

echo.
echo === ProtocolSmokeTest ===
java -cp "out;out_test" ProtocolSmokeTest

echo.
echo === ClientStackTest ===
java -cp "out;out_test" ClientStackTest

echo.
echo Dung server kiem thu...
taskkill /FI "WINDOWTITLE eq Caro Test Server*" /T /F >nul 2>nul
endlocal
