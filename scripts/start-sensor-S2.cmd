@echo off
chcp 65001 >nul
set MAVEN_OPTS=-Dfile.encoding=UTF-8
cd /d "%~dp0.."
call mvn -q exec:java -Dexec.mainClass=iot.sensors.Sensor -Dexec.args="S2 5000 5"
