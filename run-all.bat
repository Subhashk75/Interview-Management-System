@echo off
echo ========================================================
echo   Starting Interview Management System (IMS) Services
echo ========================================================

set ROOT=%~dp0

echo [1/2] Starting Python FastAPI Backend on port 8080...
start "IMS FastAPI Backend" cmd /k "cd /d "%ROOT%backend" && "%ROOT%backend\.venv\Scripts\python.exe" -m uvicorn app.main:app --host 0.0.0.0 --port 8080 --reload"

timeout /t 3 /nobreak >nul

echo [2/2] Starting Next.js Frontend on port 3000...
start "IMS Frontend" cmd /k "cd /d "%ROOT%frontend" && npm run dev"

echo ========================================================
echo Both services launched in separate windows!
echo - Frontend:  http://localhost:3000
echo - Backend:   http://localhost:8080/api/v1
echo - Swagger:   http://localhost:8080/swagger-ui.html
echo - ReDoc:     http://localhost:8080/redoc
echo ========================================================
pause
