Write-Host "========================================================" -ForegroundColor Cyan
Write-Host "  Starting Interview Management System (IMS) Services" -ForegroundColor Cyan
Write-Host "========================================================" -ForegroundColor Cyan

$root = $PSScriptRoot
$pythonExe = "$root\backend\.venv\Scripts\python.exe"

Write-Host "`n[1/2] Starting Python FastAPI Backend on port 8080..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\backend'; & '$pythonExe' -m uvicorn app.main:app --host 0.0.0.0 --port 8080 --reload"

Start-Sleep -Seconds 3

Write-Host "`n[2/2] Starting Next.js Frontend on port 3000..." -ForegroundColor Yellow
Start-Process powershell -ArgumentList "-NoExit", "-Command", "Set-Location '$root\frontend'; npm run dev"

Write-Host "`n========================================================" -ForegroundColor Green
Write-Host " All services started successfully!" -ForegroundColor Green
Write-Host " - Frontend:  http://localhost:3000" -ForegroundColor Green
Write-Host " - Backend:   http://localhost:8080/api/v1" -ForegroundColor Green
Write-Host " - Swagger:   http://localhost:8080/swagger-ui.html" -ForegroundColor Green
Write-Host " - ReDoc:     http://localhost:8080/redoc" -ForegroundColor Green
Write-Host "========================================================" -ForegroundColor Green
