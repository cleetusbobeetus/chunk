@echo off
REM Rebuild the mod only (compile + unit tests). Requires JAVA_HOME to point at a JDK 21+.
cd /d "%~dp0"
call gradlew.bat clean build --no-daemon
if errorlevel 1 (echo BUILD FAILED) else (echo Built: build\libs)
pause
