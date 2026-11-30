from datetime import datetime, timedelta, timezone
from decimal import Decimal
import pytest
from app.models.job import JobApplication, JobPosting, CandidateProfile
from app.models.user import Department, User

def test_interview_lifecycle_and_conflict_detection(
    client, hr_headers, interviewer_headers, interviewer_2_headers, db_session
):
    # 1. Ensure Department, Job, Candidate, Application exist
    eng = db_session.query(Department).filter(Department.code == "ENG").first()
    hr_user = db_session.query(User).filter(User.username == "hr_test").first()
    candidate_user = db_session.query(User).filter(User.username == "candidate_test").first()
    interviewer1 = db_session.query(User).filter(User.username == "interviewer_test").first()
    interviewer2 = db_session.query(User).filter(User.username == "interviewer_two").first()

    # Create job posting
    job = JobPosting(
        title="Test Backend Engineer",
        department_id=eng.id,
        location="Remote",
        employment_type="FULL_TIME",
        experience_level="SENIOR",
        description="Testing job",
        requirements="Python, FastAPI",
        status="PUBLISHED",
        posted_by=hr_user.id,
    )
    db_session.add(job)
    db_session.commit()

    # Create candidate profile and job application
    profile = CandidateProfile(
        user_id=candidate_user.id,
        first_name="Candidate",
        last_name="Test",
        email=candidate_user.email,
        phone="+1234567890",
    )
    db_session.add(profile)
    db_session.commit()

    application = JobApplication(
        job_id=job.id,
        candidate_id=profile.id,
        status="SHORTLISTED",
    )
    db_session.add(application)
    db_session.commit()

    # 2. Create Interview Round
    round_payload = {
        "roundOrder": 1,
        "name": "Technical System Design",
        "type": "TECHNICAL",
        "durationMinutes": 60,
    }
    round_resp = client.post(
        f"/api/v1/interviews/rounds/{job.id}",
        json=round_payload,
        headers=hr_headers,
    )
    assert round_resp.status_code == 201
    round_id = round_resp.json()["data"]["id"]

    # 3. Schedule Interview (tomorrow at 10:00 UTC)
    start_time = datetime.now(timezone.utc) + timedelta(days=1)
    if start_time.weekday() >= 5:
        start_time = start_time + timedelta(days=2)
    start_time = start_time.replace(hour=10, minute=0, second=0, microsecond=0)
    end_time = start_time + timedelta(hours=1)

    sched_payload = {
        "applicationId": application.id,
        "roundId": round_id,
        "scheduledStartTime": start_time.isoformat(),
        "scheduledEndTime": end_time.isoformat(),
        "interviewType": "ONLINE",
        "meetingLink": "https://meet.google.com/xyz-abc-test",
        "interviewerIds": [interviewer1.id, interviewer2.id],
    }
    sched_resp = client.post("/api/v1/interviews/schedule", json=sched_payload, headers=hr_headers)
    assert sched_resp.status_code == 201
    interview_id = sched_resp.json()["data"]["id"]
    assert sched_resp.json()["data"]["status"] == "SCHEDULED"

    # 4. Conflict Detection Test:
    conflict_payload = {
        "applicationId": application.id,
        "roundId": round_id,
        "scheduledStartTime": (start_time + timedelta(minutes=15)).isoformat(),
        "scheduledEndTime": (end_time + timedelta(minutes=15)).isoformat(),
        "interviewType": "ONLINE",
        "interviewerIds": [interviewer1.id],
    }
    conflict_resp = client.post("/api/v1/interviews/schedule", json=conflict_payload, headers=hr_headers)
    assert conflict_resp.status_code in [400, 409]
    assert "Interviewer conflict" in conflict_resp.json()["message"] or "Candidate already has another interview" in conflict_resp.json()["message"]

    # 5. Blind Evaluation Rule Test:
    scorecard_pre = client.get(
        f"/api/v1/interviews/{interview_id}/feedback", headers=interviewer_2_headers
    )
    if scorecard_pre.status_code == 200:
        assert len(scorecard_pre.json()["data"]) == 0

    # 6. Interviewer 1 submits feedback
    fb1_payload = {
        "technicalRating": 4.5,
        "communicationRating": 4.0,
        "problemSolvingRating": 4.5,
        "culturalFitRating": 5.0,
        "overallRating": 4.5,
        "recommendation": "STRONG_HIRE",
        "strengths": "Architecture, FastAPI proficiency",
        "weaknesses": "None noted",
        "detailedNotes": "Excellent grasp of distributed systems and Python internals.",
    }
    fb1_resp = client.post(
        f"/api/v1/interviews/{interview_id}/feedback",
        json=fb1_payload,
        headers=interviewer_headers,
    )
    assert fb1_resp.status_code == 201
    assert fb1_resp.json()["data"]["recommendation"] == "STRONG_HIRE"

    # 7. Interviewer 2 submits feedback
    fb2_payload = {
        "technicalRating": 4.0,
        "communicationRating": 4.0,
        "problemSolvingRating": 4.0,
        "culturalFitRating": 4.0,
        "overallRating": 4.0,
        "recommendation": "HIRE",
        "strengths": "Clean code",
        "weaknesses": "None",
        "detailedNotes": "Solid candidate with great problem solving capability.",
    }
    fb2_resp = client.post(
        f"/api/v1/interviews/{interview_id}/feedback",
        json=fb2_payload,
        headers=interviewer_2_headers,
    )
    assert fb2_resp.status_code == 201

    # 8. Now interviewer 2 reads feedback (Blind evaluation lifts once submitted)
    scorecard_post = client.get(
        f"/api/v1/interviews/{interview_id}/feedback", headers=interviewer_2_headers
    )
    assert scorecard_post.status_code == 200
    assert len(scorecard_post.json()["data"]) == 2
