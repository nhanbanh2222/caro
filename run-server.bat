@echo off
call compile.bat
if errorlevel 1 exit /b %errorlevel%
java -cp "out;lib\mssql-jdbc.jar" com.dmx.caro.server.GameServer
