from contextlib import asynccontextmanager
from datetime import date, datetime, time, timezone
import logging
import os
from typing import List

from fastapi import FastAPI, HTTPException, Request, status
from fastapi.exceptions import RequestValidationError
from fastapi.middleware.cors import CORSMiddleware
from fastapi.responses import JSONResponse
from sqlalchemy.exc import IntegrityError

from app.api.v1.router import api_router
from app.core.config import settings
from app.core.security import get_password_hash
from app.database.connection import SessionLocal, engine
from app.models.user import Department, Role, User, WorkingSchedule
from app.schemas.common import ApiErrorResponse, ValidationErrorItem

logging.basicConfig(
    level=logging.INFO,
    format="%(asctime)s [%(levelname)s] %(name)s - %(message)s",
)
logger = logging.getLogger("ims_main")


def init_db_seed():
    """Initializes master roles, departments, and baseline system users if not present."""
    db = SessionLocal()
    try:
        logger.info("Verifying baseline master roles and departments...")

        # 1. Master Roles
        role_definitions = [
            ("ADMIN", "System Administrator with full access to accounts and configurations"),
            ("HR", "Human Resources Manager and Recruitment Coordinator"),
            ("INTERVIEWER", "Technical or Domain Interviewer evaluating candidates"),
            ("MANAGER", "Hiring Manager overseeing department requisitions and team leave"),
            ("CANDIDATE", "External or registered applicant applying for positions"),
        ]
        for role_name, desc in role_definitions:
            existing = db.query(Role).filter(Role.name == role_name).first()
            if not existing:
                db.add(Role(name=role_name, description=desc))
        db.commit()

        # 2. Standard Departments
        dept_definitions = [
            ("Engineering", "ENG", "Software Engineering, Infrastructure and Architecture"),
            ("Talent Acquisition", "TA", "Human Resources, Sourcing and Recruitment"),
            ("Product Management", "PM", "Product Strategy, UX and Design"),
            ("Operations", "OPS", "IT Systems, Compliance and Business Operations"),
        ]
        for name, code, desc in dept_definitions:
            existing = db.query(Department).filter(Department.code == code).first()
            if not existing:
                db.add(Department(name=name, code=code, description=desc))
        db.commit()

        # 3. Baseline Users if none exist
        user_count = db.query(User).count()
        if user_count == 0:
            logger.info("Bootstrapping initial system users...")
            admin_role = db.query(Role).filter(Role.name == "ADMIN").first()
            hr_role = db.query(Role).filter(Role.name == "HR").first()
            interviewer_role = db.query(Role).filter(Role.name == "INTERVIEWER").first()
            manager_role = db.query(Role).filter(Role.name == "MANAGER").first()
            candidate_role = db.query(Role).filter(Role.name == "CANDIDATE").first()

            eng_dept = db.query(Department).filter(Department.code == "ENG").first()
            hr_dept = db.query(Department).filter(Department.code == "TA").first()

            users_to_seed = [
                User(
                    username="admin",
                    full_name="System Administrator",
                    email="admin@ims.internal",
                    password_hash=get_password_hash("AdminPassword123!"),
                    role_id=admin_role.id,
                    department_id=eng_dept.id if eng_dept else None,
                    designation="Platform Architect",
                    status="ACTIVE",
                    must_change_password=False,
                    joining_date=date(2026, 1, 1),
                ),
                User(
                    username="hr_sarah",
                    full_name="Sarah Connor",
                    email="hr@ims.internal",
                    password_hash=get_password_hash("TempPassword123!"),
                    role_id=hr_role.id,
                    department_id=hr_dept.id if hr_dept else None,
                    designation="Talent Acquisition Lead",
                    status="ACTIVE",
                    must_change_password=True,
                    joining_date=date(2026, 2, 1),
                ),
                User(
                    username="tech_david",
                    full_name="David Ross",
                    email="interviewer@ims.internal",
                    password_hash=get_password_hash("TempPassword123!"),
                    role_id=interviewer_role.id,
                    department_id=eng_dept.id if eng_dept else None,
                    designation="Principal Staff Engineer",
                    status="ACTIVE",
                    must_change_password=True,
                    joining_date=date(2026, 2, 15),
                ),
                User(
                    username="mgr_elena",
                    full_name="Elena Miller",
                    email="manager@ims.internal",
                    password_hash=get_password_hash("TempPassword123!"),
                    role_id=manager_role.id,
                    department_id=eng_dept.id if eng_dept else None,
                    designation="Engineering Manager",
                    status="ACTIVE",
                    must_change_password=True,
                    joining_date=date(2026, 1, 15),
                ),
                User(
                    username="cand_alex",
                    full_name="Alex Mercer",
                    email="candidate@ims.internal",
                    password_hash=get_password_hash("CandidatePassword123!"),
                    role_id=candidate_role.id,
                    status="ACTIVE",
                    must_change_password=False,
                    employment_type="CANDIDATE",
                ),
            ]
            db.add_all(users_to_seed)
            db.commit()

            # Add working schedules for internal staff (Mon-Fri 09:00 - 18:00)
            for u in users_to_seed:
                if u.role_id != candidate_role.id:
                    for day in range(1, 6):
                        db.add(
                            WorkingSchedule(
                                user_id=u.id,
                                day_of_week=day,
                                start_time=time(9, 0),
                                end_time=time(18, 0),
                                is_working_day=True,
                                timezone="UTC",
                            )
                        )
            db.commit()
            logger.info("Initialized baseline users and standard working schedules.")
    except Exception as ex:
        logger.warning(f"Database bootstrap skipped or failed: {ex}")
        db.rollback()
    finally:
        db.close()


@asynccontextmanager
async def lifespan(app: FastAPI):
    # Startup
    if os.environ.get("TESTING") != "1":
        try:
            init_db_seed()
        except Exception as ex:
            logger.warning(f"Seed initialization note: {ex}")
    yield
    # Shutdown


app = FastAPI(
    title=settings.PROJECT_NAME,
    version=settings.VERSION,
    description="Enterprise Interview Management System REST API built with FastAPI and SQLAlchemy 2.0",
    docs_url="/swagger-ui.html",
    redoc_url="/redoc",
    openapi_url="/v3/api-docs",
    lifespan=lifespan,
)

# CORS Middleware matching Next.js frontend requirements
app.add_middleware(
    CORSMiddleware,
    allow_origins=settings.CORS_ALLOWED_ORIGINS,
    allow_credentials=True,
    allow_methods=["*"],
    allow_headers=["*"],
)

# Include API V1 Router
app.include_router(api_router, prefix=settings.API_V1_STR)


# Exception Handlers ensuring unified response format compatibility
@app.exception_handler(HTTPException)
async def http_exception_handler(request: Request, exc: HTTPException):
    code_map = {
        400: "BAD_REQUEST",
        401: "UNAUTHORIZED",
        403: "ACCESS_DENIED",
        404: "RESOURCE_NOT_FOUND",
        409: "CONFLICT",
        429: "TOO_MANY_REQUESTS",
    }
    error_code = code_map.get(exc.status_code, "ERROR")
    error_response = ApiErrorResponse(
        success=False,
        errorCode=error_code,
        message=str(exc.detail),
        timestamp=datetime.now(timezone.utc),
    )
    return JSONResponse(
        status_code=exc.status_code,
        content=error_response.model_dump(by_alias=True, mode="json"),
    )


@app.exception_handler(RequestValidationError)
async def validation_exception_handler(request: Request, exc: RequestValidationError):
    errors: List[ValidationErrorItem] = []
    for err in exc.errors():
        field_name = " -> ".join(str(loc) for loc in err.get("loc", []) if loc != "body")
        errors.append(
            ValidationErrorItem(field=field_name or "body", reason=err.get("msg", "Invalid value"))
        )

    error_response = ApiErrorResponse(
        success=False,
        errorCode="VALIDATION_FAILED",
        message="Input validation failed for one or more fields",
        errors=errors,
        timestamp=datetime.now(timezone.utc),
    )
    return JSONResponse(
        status_code=status.HTTP_400_BAD_REQUEST,
        content=error_response.model_dump(by_alias=True, mode="json"),
    )


@app.exception_handler(IntegrityError)
async def integrity_error_handler(request: Request, exc: IntegrityError):
    error_response = ApiErrorResponse(
        success=False,
        errorCode="DUPLICATE_RESOURCE",
        message="A resource with matching unique identifiers already exists in the system.",
        timestamp=datetime.now(timezone.utc),
    )
    return JSONResponse(
        status_code=status.HTTP_409_CONFLICT,
        content=error_response.model_dump(by_alias=True, mode="json"),
    )


@app.exception_handler(Exception)
async def general_exception_handler(request: Request, exc: Exception):
    logger.error(f"Unhandled server error: {exc}", exc_info=True)
    error_response = ApiErrorResponse(
        success=False,
        errorCode="INTERNAL_SERVER_ERROR",
        message="An unexpected server error occurred. Please contact the system administrator.",
        timestamp=datetime.now(timezone.utc),
    )
    return JSONResponse(
        status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
        content=error_response.model_dump(by_alias=True, mode="json"),
    )
