@echo off
cd /d "%~dp0"
rem Serves Jot to this PC only (never to the rest of the network) and only the app's own files.
rem open the browser after the server has had a moment to start
start "" /b cmd /c "timeout /t 2 >nul & start http://localhost:8040"
py serve.pyw 2>nul || python serve.pyw 2>nul || (echo Python was not found. Install it from python.org, or just double-click index.html. & pause)
