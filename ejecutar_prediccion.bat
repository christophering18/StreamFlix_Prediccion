@echo off
rem Ejecuta solo el codigo de prediccion de StreamFlix (sin frontend) y deja la ventana abierta.
chcp 65001 > nul
cd /d "%~dp0"
title StreamFlix - Codigo de prediccion (J48)
set "MAVEN_OPTS=--enable-native-access=ALL-UNNAMED -Dstdout.encoding=UTF-8"
call "C:\netbeans\java\maven\bin\mvn.cmd" -q compile exec:java
echo.
echo ===== Fin de la prediccion. Revisa los resultados arriba. =====
pause
