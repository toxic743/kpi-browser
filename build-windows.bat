@echo off
rem ---------------------------------------------------------------------------
rem  Збирання KPI Browser для Windows: папка з KPI Browser.exe та вбудованою Java.
rem  Потрібно: JDK 17 або 21 (з jpackage) і Apache Maven, обидва в PATH.
rem  Результат: target\dist\KPI Browser\  і архів target\KPI-Browser-windows.zip
rem ---------------------------------------------------------------------------
chcp 65001 >nul
setlocal
cd /d "%~dp0"

where mvn >nul 2>nul || (echo [!] Maven не знайдено в PATH. & exit /b 1)
where jpackage >nul 2>nul || (echo [!] jpackage не знайдено: встановіть JDK 17 або 21 і додайте його bin до PATH. & exit /b 1)

echo [1/3] Компіляція, тести, збирання jar...
call mvn -q -B clean package
if errorlevel 1 (echo [!] Maven завершився з помилкою. & exit /b 1)

echo [2/3] Створення застосунку з вбудованою Java...
rem До JDK 21 включно криптографія для HTTPS (SunEC) лежить в окремому модулі jdk.crypto.ec.
set MODULES=java.desktop,java.net.http,java.sql,java.logging,jdk.httpserver,jdk.charsets
java --list-modules 2>nul | findstr /b "jdk.crypto.ec@" >nul && set MODULES=%MODULES%,jdk.crypto.ec
if exist target\jpackage-input rmdir /s /q target\jpackage-input
mkdir target\jpackage-input
copy /y target\kpi-browser-1.0.jar target\jpackage-input\ >nul

jpackage --type app-image ^
  --name "KPI Browser" --app-version 1.0 --vendor "KPI" ^
  --input target\jpackage-input --main-jar kpi-browser-1.0.jar --main-class ua.kpi.browser.Main ^
  --dest target\dist ^
  --add-modules %MODULES% ^
  --jlink-options "--strip-debug --no-man-pages --no-header-files" ^
  --add-launcher "KPI Browser 2=packaging\second-profile.properties"
if errorlevel 1 (echo [!] jpackage завершився з помилкою. & exit /b 1)

echo [3/3] Пакування в архів...
powershell -NoProfile -Command "Compress-Archive -Path 'target\dist\KPI Browser' -DestinationPath 'target\KPI-Browser-windows.zip' -Force"

echo.
echo Готово: target\dist\KPI Browser\KPI Browser.exe
echo Архів для користувача: target\KPI-Browser-windows.zip
endlocal
