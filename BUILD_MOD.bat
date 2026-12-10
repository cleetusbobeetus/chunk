@echo off
REM Rebuild the mod only (compile + unit tests). Requires JAVA_HOME to point at a JDK 21+.
cd /d "%~dp0ChunkChange-2.6.0-source-extracted\ChunkChange-2.6.0-no-roulette"
call gradlew.bat clean build --no-daemon
if errorlevel 1 (echo BUILD FAILED) else (echo Built: build\libs)
pause
