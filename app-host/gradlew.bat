@echo off
setlocal
set VER=8.11.1
set DEST=%USERPROFILE%\.gradle\wrapper\dists\gradle-%VER%-bin
set BIN=%DEST%\gradle-%VER%\bin\gradle.bat
if not exist "%BIN%" (
  mkdir "%DEST%" 2>nul
  powershell -Command "Invoke-WebRequest https://services.gradle.org/distributions/gradle-%VER%-bin.zip -OutFile '%DEST%\g.zip'"
  powershell -Command "Expand-Archive '%DEST%\g.zip' -DestinationPath '%DEST%' -Force"
  del "%DEST%\g.zip"
)
call "%BIN%" %*