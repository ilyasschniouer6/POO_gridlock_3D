@echo off
setlocal
if exist "%USERPROFILE%\.jdks\openjdk-21.0.2\bin\java.exe" (
    set "JAVA_HOME=%USERPROFILE%\.jdks\openjdk-21.0.2"
)
if "%~1"=="" (
    call "%~dp0..\gradlew.bat" run -Ppreview
) else (
    call "%~dp0..\gradlew.bat" %*
)
