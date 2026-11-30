from datetime import date, datetime, time, timezone
from decimal import Decimal
import os
import sys

# Set testing environment variable before anything else loads
os.environ["TESTING"] = "1"

import pytest
from fastapi.testclient import TestClient
from sqlalchemy import create_engine, StaticPool
from sqlalchemy.orm import sessionmaker

# Add backend to sys.path
sys.path.insert(0, os.path.dirname(os.path.dirname(os.path.abspath(__file__))))

from app.core.jwt import generate_access_token
from app.core.security import get_password_hash
from app.database.base import Base
from app.database.session import get_db
from app.main import app
from app.models.job import JobPosting, CandidateProfile, JobApplication
from app.models.user import Department, Role, User, WorkingSchedule

# In-memory SQLite for testing
SQLALCHEMY_DATABASE_URL = "sqlite:///:memory:"

test_engine = create_engine(
    SQLALCHEMY_DATABASE_URL,
    connect_args={"check_same_thread": False},
    poolclass=StaticPool,
)
TestingSessionLocal = sessionmaker(autocommit=False, autoflush=False, bind=test_engine)


@pytest.fixture(scope="session", autouse=True)
def setup_database():
    Base.metadata.create_all(bind=test_engine)
    db = TestingSessionLocal()

    # Seed Master Roles
    roles = {
        "ADMIN": Role(name="ADMIN", description="Administrator"),
        "HR": Role(name="HR", description="HR Recruiter"),
        "INTERVIEWER": Role(name="INTERVIEWER", description="Technical Interviewer"),
        "MANAGER": Role(name="MANAGER", description="Hiring Manager"),
        "CANDIDATE": Role(name="CANDIDATE", description="Candidate"),
    }
    for r in roles.values():
        db.add(r)
    db.commit()

    # Seed Departments
    eng_dept = Department(name="Engineering", code="ENG", description="Software Eng")
    ta_dept = Department(name="Talent Acquisition", code="TA", description="Recruitment")
    db.add_all([eng_dept, ta_dept])
    db.commit()

    # Seed Users
    hashed_pwd = get_password_hash("TestPassword123!")
    admin_user = User(
        username="admin_test",
        full_name="Admin Test",
        email="admin@test.com",
        password_hash=hashed_pwd,
        role_id=roles["ADMIN"].id,
        department_id=eng_dept.id,
        status="ACTIVE",
        must_change_password=False,
    )
    hr_user = User(
        username="hr_test",
        full_name="HR Test",
        email="hr@test.com",
        password_hash=hashed_pwd,
        role_id=roles["HR"].id,
        department_id=ta_dept.id,
        status="ACTIVE",
        must_change_password=False,
    )
    interviewer_user = User(
        username="interviewer_test",
        full_name="Interviewer Test",
        email="interviewer@test.com",
        password_hash=hashed_pwd,
        role_id=roles["INTERVIEWER"].id,
        department_id=eng_dept.id,
        status="ACTIVE",
        must_change_password=False,
    )
    interviewer_2 = User(
        username="interviewer_two",
        full_name="Second Interviewer",
        email="interviewer2@test.com",
        password_hash=hashed_pwd,
        role_id=roles["INTERVIEWER"].id,
        department_id=eng_dept.id,
        status="ACTIVE",
        must_change_password=False,
    )
    candidate_user = User(
        username="candidate_test",
        full_name="Candidate Test",
        email="candidate@test.com",
        password_hash=hashed_pwd,
        role_id=roles["CANDIDATE"].id,
        status="ACTIVE",
        must_change_password=False,
        employment_type="CANDIDATE",
    )
    db.add_all([admin_user, hr_user, interviewer_user, interviewer_2, candidate_user])
    db.commit()

    # Working schedules for interviewers (Mon-Fri 08:00 - 19:00)
    for u in [admin_user, hr_user, interviewer_user, interviewer_2]:
        for day in range(1, 6):
            db.add(
                WorkingSchedule(
                    user_id=u.id,
                    day_of_week=day,
                    start_time=time(8, 0),
                    end_time=time(19, 0),
                    is_working_day=True,
                    timezone="UTC",
                )
            )
    db.commit()
    db.close()

    yield
    Base.metadata.drop_all(bind=test_engine)


@pytest.fixture
def db_session():
    db = TestingSessionLocal()
    try:
        yield db
    finally:
        db.close()


@pytest.fixture
def client(db_session):
    def override_get_db():
        try:
            yield db_session
        finally:
            pass

    app.dependency_overrides[get_db] = override_get_db
    with TestClient(app) as test_client:
        yield test_client
    app.dependency_overrides.clear()


@pytest.fixture
def admin_headers(db_session):
    user = db_session.query(User).filter(User.username == "admin_test").first()
    token = generate_access_token(user.id, user.email, user.username, "ADMIN")
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def hr_headers(db_session):
    user = db_session.query(User).filter(User.username == "hr_test").first()
    token = generate_access_token(user.id, user.email, user.username, "HR")
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def interviewer_headers(db_session):
    user = db_session.query(User).filter(User.username == "interviewer_test").first()
    token = generate_access_token(user.id, user.email, user.username, "INTERVIEWER")
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def interviewer_2_headers(db_session):
    user = db_session.query(User).filter(User.username == "interviewer_two").first()
    token = generate_access_token(user.id, user.email, user.username, "INTERVIEWER")
    return {"Authorization": f"Bearer {token}"}


@pytest.fixture
def candidate_headers(db_session):
    user = db_session.query(User).filter(User.username == "candidate_test").first()
    token = generate_access_token(user.id, user.email, user.username, "CANDIDATE")
    return {"Authorization": f"Bearer {token}"}
