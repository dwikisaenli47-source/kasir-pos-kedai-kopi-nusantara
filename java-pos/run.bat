@echo off
setlocal
cd /d "%~dp0"

if not exist lib mkdir lib

if not exist "lib\postgresql-42.7.5.jar" (
  echo Mengunduh postgresql-42.7.5.jar...
  powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/postgresql/postgresql/42.7.5/postgresql-42.7.5.jar' -OutFile 'lib\postgresql-42.7.5.jar' -UseBasicParsing"
)
if not exist "lib\sqlite-jdbc-3.49.1.0.jar" (
  echo Mengunduh sqlite-jdbc-3.49.1.0.jar...
  powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/xerial/sqlite-jdbc/3.49.1.0/sqlite-jdbc-3.49.1.0.jar' -OutFile 'lib\sqlite-jdbc-3.49.1.0.jar' -UseBasicParsing"
)
if not exist "lib\slf4j-api-2.0.16.jar" (
  echo Mengunduh slf4j-api-2.0.16.jar...
  powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/slf4j/slf4j-api/2.0.16/slf4j-api-2.0.16.jar' -OutFile 'lib\slf4j-api-2.0.16.jar' -UseBasicParsing"
)
if not exist "lib\slf4j-nop-2.0.16.jar" (
  echo Mengunduh slf4j-nop-2.0.16.jar...
  powershell -NoProfile -Command "Invoke-WebRequest -Uri 'https://repo1.maven.org/maven2/org/slf4j/slf4j-nop/2.0.16/slf4j-nop-2.0.16.jar' -OutFile 'lib\slf4j-nop-2.0.16.jar' -UseBasicParsing"
)

if not exist bin mkdir bin
dir /s /b src\*.java > sources.txt

javac -encoding UTF-8 -cp "lib\*" -d bin @sources.txt
set BUILD_ERR=%ERRORLEVEL%
del sources.txt

if %BUILD_ERR% neq 0 (
  echo Gagal mengompilasi aplikasi Java POS.
  pause
  exit /b %BUILD_ERR%
)

java "-Dfile.encoding=UTF-8" -cp "bin;lib\*" com.kasir.Main
