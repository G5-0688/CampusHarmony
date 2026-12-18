@echo off
setlocal
cd /d "%~dp0"
if not exist "target\console" mkdir "target\console"
javac -encoding UTF-8 --release 17 -d target\console -sourcepath src\main\java src\main\java\com\campusharmony\demo\CampusHarmonyJavaDemo.java
if errorlevel 1 goto failed
java -cp target\console com.campusharmony.demo.CampusHarmonyJavaDemo
if errorlevel 1 goto failed
pause
exit /b 0

:failed
echo Check that a JDK version 17 or later is installed and both java and javac are on PATH.
pause
exit /b 1
