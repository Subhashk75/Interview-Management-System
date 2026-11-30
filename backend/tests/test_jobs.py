import pytest
from app.models.user import Department, User

def test_create_and_publish_job(client, hr_headers, db_session):
    eng = db_session.query(Department).filter(Department.code == "ENG").first()
    payload = {
        "title": "Senior Python Backend Engineer",
        "description": "Building high performance microservices with FastAPI",
        "requirements": "Proficiency in FastAPI, Python 3.12, and MySQL",
        "departmentId": eng.id,
        "location": "Remote / New York",
        "employmentType": "FULL_TIME",
        "experienceLevel": "SENIOR",
        "salaryMin": 120000,
        "salaryMax": 160000,
        "currency": "USD",
    }
    response = client.post("/api/v1/jobs", json=payload, headers=hr_headers)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["title"] == "Senior Python Backend Engineer"
    assert data["data"]["status"] == "DRAFT"

    # Publish the job
    job_id = data["data"]["id"]
    pub_payload = {
        "title": "Senior Python Backend Engineer",
        "status": "PUBLISHED",
    }
    pub_resp = client.put(
        f"/api/v1/jobs/{job_id}",
        json=pub_payload,
        headers=hr_headers,
    )
    assert pub_resp.status_code == 200
    assert pub_resp.json()["data"]["status"] == "PUBLISHED"


def test_public_jobs_listing(client):
    response = client.get("/api/v1/jobs/public")
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert "content" in data["data"]
    jobs = data["data"]["content"]
    assert any(j["title"] == "Senior Python Backend Engineer" for j in jobs)


def test_candidate_apply_and_duplicate_rejection(client, candidate_headers, db_session):
    from app.models.job import JobPosting
    job = db_session.query(JobPosting).filter(JobPosting.title == "Senior Python Backend Engineer").first()
    assert job is not None

    apply_payload = {
        "firstName": "Candidate",
        "lastName": "Test",
        "email": "candidate@test.com",
        "phone": "+1234567890",
        "resumeUrl": "https://example.com/resumes/candidate.pdf",
        "coverLetter": "Excited to apply for this FastAPI role!",
        "skillsSummary": "Python, FastAPI, Docker",
        "experienceYears": 5.5,
    }

    # 1. First application succeeds
    response = client.post(
        f"/api/v1/jobs/{job.id}/apply",
        json=apply_payload,
        headers=candidate_headers,
    )
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["status"] == "APPLIED"

    # 2. Duplicate application fails with 400/409
    dup_resp = client.post(
        f"/api/v1/jobs/{job.id}/apply",
        json=apply_payload,
        headers=candidate_headers,
    )
    assert dup_resp.status_code in [400, 409]


def test_update_application_status(client, hr_headers, db_session):
    from app.models.job import JobApplication
    app_record = db_session.query(JobApplication).first()
    assert app_record is not None

    response = client.patch(
        f"/api/v1/jobs/applications/{app_record.id}/status?status=SHORTLISTED",
        headers=hr_headers,
    )
    assert response.status_code == 200
    assert response.json()["data"]["status"] == "SHORTLISTED"
