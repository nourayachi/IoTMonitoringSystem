@echo off
chcp 65001 >nul
set MAVEN_OPTS=-Dfile.encoding=UTF-8
cd /d "%~dp0.."
call mvn -q exec:java -Dexec.mainClass=iot.intervention.InterventionService -Dexec.args="MAINTENANCE"
