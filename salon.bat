@echo off
rem Salon TV araclari: cift tikla. Istersen IP ver: salon.bat 192.168.1.50
powershell -NoProfile -ExecutionPolicy Bypass -File "%~dp0salon.ps1" %*
pause
