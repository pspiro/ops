@echo off
REM Compile and launch the read-only Ops Dashboard (Java/Swing).
setlocal
set HERE=%~dp0
set SRC=%HERE%src\opsui\OpsDashboard.java
set OUT=%HERE%out
set OPSDIR=%HERE%..

if not exist "%OUT%" mkdir "%OUT%"

echo Compiling...
javac -encoding UTF-8 -d "%OUT%" "%SRC%"
if errorlevel 1 ( echo Compile failed. & exit /b 1 )

echo Launching Ops Dashboard...
java -cp "%OUT%" opsui.OpsDashboard "%OPSDIR%"
endlocal
