@echo off
chcp 65001 >nul
set MAVEN_OPTS=-Dfile.encoding=UTF-8
cd /d "%~dp0.."
echo Compilation...
call mvn -q clean compile
if errorlevel 1 (echo Echec de la compilation & exit /b 1)
echo Verifie qu'ActiveMQ tourne sur localhost:61616 avant de continuer.
pause
rem Ordre important: les abonnes (topics non durables) AVANT la Gateway et les capteurs
start "AlertService" cmd /k "scripts\start-alerts.cmd"
start "Intervention - Refroidissement" cmd /k "scripts\start-intervention-cooling.cmd"
start "Intervention - Maintenance" cmd /k "scripts\start-intervention-maintenance.cmd"
start "Intervention - Securite" cmd /k "scripts\start-intervention-security.cmd"
start "Dashboard console" cmd /k "scripts\start-dashboard.cmd"
start "Plateforme web" cmd /k "scripts\start-web.cmd"
timeout /t 6 /nobreak >nul
start "Gateway" cmd /k "scripts\start-gateway.cmd"
timeout /t 4 /nobreak >nul
start "Capteur S1" cmd /k "scripts\start-sensor-S1.cmd"
start "Capteur S2" cmd /k "scripts\start-sensor-S2.cmd"
start "Capteur S3" cmd /k "scripts\start-sensor-S3.cmd"
timeout /t 5 /nobreak >nul
start http://localhost:8080
