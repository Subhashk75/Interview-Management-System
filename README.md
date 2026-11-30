# Enterprise Interview Management System (IMS)

[![Python 3.12+](https://img.shields.io/badge/Python-3.12%2B-blue.svg)](https://www.python.org/)
[![FastAPI](https://img.shields.io/badge/FastAPI-0.115%2B-009688.svg)](https://fastapi.tiangolo.com/)
[![SQLAlchemy 2.0](https://img.shields.io/badge/SQLAlchemy-2.0-red.svg)](https://www.sqlalchemy.org/)
[![Alembic](https://img.shields.io/badge/Alembic-Migrations-orange.svg)](https://alembic.sqlalchemy.org/)
[![Next.js](https://img.shields.io/badge/Next.js-App%20Router-black.svg)](https://nextjs.org/)
[![TypeScript](https://img.shields.io/badge/TypeScript-5.x-blue.svg)](https://www.typescriptlang.org/)
[![MySQL](https://img.shields.io/badge/MySQL-8.0-blue.svg)](https://www.mysql.com/)
[![Tailwind CSS](https://img.shields.io/badge/Tailwind%20CSS-3.x-38B2AC.svg)](https://tailwindcss.com/)
[![Pytest](https://img.shields.io/badge/Pytest-22%2F22%20Passed-brightgreen.svg)](https://pytest.org/)

A modern, enterprise-grade, centralized **Interview Management System (IMS)** designed to streamline the complete talent acquisition interview lifecycle. The system provides role-isolated dashboards, automated multi-interviewer scheduling, atomic concurrency-safe conflict prevention, blind scorecard evaluations, employee leave & holiday management, and recruitment pipeline analytics.

---

## 🏛️ System Architecture & Technology Stack

### Backend
- **Language / Runtime:** Python 3.12+ / 3.14
- **Web Framework:** FastAPI (High performance ASGI)
- **ASGI Server:** Uvicorn
- **ORM & Data Layer:** SQLAlchemy 2.0 (Strict mapped columns and declarative relationships)
- **Database Migrations:** Alembic
- **Database:** MySQL 8.0 (Driver: PyMySQL with SSL/auth fallback)
- **Data Validation & Serialization:** Pydantic v2
- **Authentication & Security:** Stateless JWT (PyJWT), BCrypt password hashing, refresh token rotation with secure HTTP-only cookies (`ims_refresh_token`), mandatory first-login password change enforcement
- **Email Dispatch:** Python SMTP with mock fallback for local development
- **API Documentation:** Interactive OpenAPI 3.0 / Swagger UI (`/swagger-ui.html`) and ReDoc (`/redoc`)
- **Testing:** Pytest & TestClient (In-memory SQLite isolation with 100% test pass rate)

### Frontend
- **Framework:** Next.js (App Router) with TypeScript (Strict Mode)
- **Styling & Components:** Tailwind CSS, Shadcn UI (Radix UI primitives), Lucide React icons
- **Form Management:** React Hook Form + Zod schema validation
- **State & Data Fetching:** TanStack Query (React Query v5), Zustand
- **API Client:** Axios with automated JWT Bearer injection and token refresh interceptors
- **Data Visualizations:** Recharts (Recruitment funnel, stage velocity, interviewer workload)

### Infrastructure & Deployment
- **Containerization:** Multi-stage Docker builds, Docker Compose orchestration (`docker-compose.yml`)
- **Environment Management:** Environment-based `.env` configuration for staging and production

---

## 👥 Role-Based Access Control (RBAC)

The system enforces strict permission boundaries across 5 distinct user roles:

1. **Admin (`ADMIN` / `ROLE_ADMIN`):** Account provisioning with temporary passwords, role management, user activation/deactivation, organizational departments, and centralized audit logging.
2. **HR / Recruiter (`HR` / `ROLE_HR`):** Candidate creation, resume parsing/upload, job requisition management, multi-interviewer scheduling with conflict checks, pipeline stage progression, and recruitment velocity reports.
3. **Interviewer (`INTERVIEWER` / `ROLE_INTERVIEWER`):** Assigned interview calendar, candidate resume review, availability slot management, structured evaluation submission, and **blind scorecard isolation** (cannot see peer scores until their own is submitted).
4. **Hiring Manager (`MANAGER` / `ROLE_MANAGER`):** Department requisition monitoring, candidate debrief review, hiring approvals, team interviewer workload/fatigue analytics, and leave approvals.
5. **Candidate (`CANDIDATE` / `ROLE_CANDIDATE`):** View interview schedule in localized browser timezone, access video meeting links and round instructions, and submit job applications.

---

## ⚡ Getting Started (Local Development)

### Prerequisites
- Python 3.12+ (or 3.14)
- Node.js 20+ & npm
- MySQL 8.0 (Running on port 3306)

### 1. One-Click Launcher (Windows)

Use the automated launch script to start both Backend and Frontend in separate windows:

```cmd
run-all.bat
```
or in PowerShell:
```powershell
.\run-all.ps1
```

### 2. Manual Startup

#### Backend (FastAPI):
```powershell
cd backend
# Create virtual environment if not already created
python -m venv .venv
.\.venv\Scripts\Activate.ps1

# Install dependencies
pip install -r requirements.txt

# Start FastAPI server on port 8080 (hot-reloading enabled)
uvicorn app.main:app --host 0.0.0.0 --port 8080 --reload
```

#### Frontend (Next.js):
```powershell
cd frontend
npm install
npm run dev
```

### 3. Service Access Endpoints

- **Frontend Application:** [http://localhost:3000](http://localhost:3000)
- **FastAPI REST API Base:** [http://localhost:8080/api/v1](http://localhost:8080/api/v1)
- **Interactive Swagger UI:** [http://localhost:8080/swagger-ui.html](http://localhost:8080/swagger-ui.html)
- **ReDoc Documentation:** [http://localhost:8080/redoc](http://localhost:8080/redoc)
- **API Health Check:** [http://localhost:8080/api/v1/health](http://localhost:8080/api/v1/health)

---

## 🧪 Running the Pytest Test Suite

The test suite runs with in-memory SQLite and mock services, requiring no external database or network dependencies:

```powershell
cd backend
.\.venv\Scripts\pytest.exe tests/ -v
```

**Test Coverage Summary (22/22 Passing):**
- `tests/test_auth.py`: Login authentication, BCrypt verification, candidate self-signup, duplicate prevention, JWT Bearer `/me`, password change, forgot/reset password, and refresh token cookie rotation with session revocation.
- `tests/test_users.py`: Admin user provisioning, paginated search, user profile update, account suspension/activation, department assignment, and system metrics.
- `tests/test_jobs.py`: Job requisition creation, draft-to-published lifecycle, public listing, candidate application submission, duplicate prevention, and recruitment stage progression.
- `tests/test_interviews.py`: Interview round configuration, scheduling, 4-tier scheduling conflict detection, blind evaluation scorecard privacy rule, and multi-interviewer evaluations.
- `tests/test_leaves.py`: Holiday management, leave application with working-day calculations (excluding weekends/holidays), personal leave history, and HR/Manager decision approvals.

---

## 🔒 Security Baseline
- **Zero-Trust Backend Authorization:** FastAPI dependency injection enforces strict role permissions (`require_roles`, `require_hr_or_admin`, `require_interviewer_or_above`).
- **First-Login Password Change:** Accounts created with temporary passwords cannot access any business functionality until their password is changed.
- **Blind Scorecard Privacy:** Interviewers cannot view peer scorecards until their own scorecard is submitted, eliminating anchoring bias.
- **Atomic Double-Booking Prevention:** Four-tier conflict engine verifies candidate availability, interviewer working hours, leave applications, and overlapping interview sessions.
- **CSRF & Refresh Token Protection:** Refresh tokens are bound to user agent and IP, stored hashed in `user_sessions`, and delivered via HTTP-only cookies.
