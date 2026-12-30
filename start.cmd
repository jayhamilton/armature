@echo off
rem Builds and starts Armature on Windows. The work is in start.ps1.
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0start.ps1"
exit /b %errorlevel%
