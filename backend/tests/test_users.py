import pytest
from app.models.user import Department, Role, User

def test_list_users(client, admin_headers):
    response = client.get("/api/v1/users", headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert "content" in data["data"]
    assert len(data["data"]["content"]) >= 4


def test_get_user_by_id(client, admin_headers, db_session):
    admin = db_session.query(User).filter(User.username == "admin_test").first()
    response = client.get(f"/api/v1/users/{admin.id}", headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["data"]["username"] == "admin_test"


def test_create_user_by_admin(client, admin_headers, db_session):
    eng = db_session.query(Department).filter(Department.code == "ENG").first()
    payload = {
        "fullName": "New Manager",
        "email": "manager_new@test.com",
        "username": "managernew",
        "role": "MANAGER",
        "departmentId": eng.id,
        "employmentType": "FULL_TIME",
    }
    response = client.post("/api/v1/users", json=payload, headers=admin_headers)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["user"]["email"] == "manager_new@test.com"
    assert data["data"]["user"]["role"] == "MANAGER"


def test_update_user(client, admin_headers, db_session):
    user = db_session.query(User).filter(User.username == "interviewer_test").first()
    payload = {
        "fullName": "Updated Interviewer Name",
        "phone": "+9876543210",
    }
    response = client.put(f"/api/v1/users/{user.id}", json=payload, headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["data"]["fullName"] == "Updated Interviewer Name"
    assert data["data"]["phone"] == "+9876543210"


def test_update_user_status(client, admin_headers, db_session):
    user = db_session.query(User).filter(User.username == "interviewer_two").first()
    payload = {
        "status": "SUSPENDED",
    }
    response = client.patch(f"/api/v1/users/{user.id}/status", json=payload, headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["data"]["status"] == "SUSPENDED"


def test_user_metrics(client, admin_headers):
    response = client.get("/api/v1/users/metrics", headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert "totalUsers" in data["data"]
    assert "activeUsers" in data["data"]
    assert "managerCount" in data["data"]


def test_candidate_forbidden_from_creating_user(client, candidate_headers):
    payload = {
        "fullName": "Hacker User",
        "email": "hacker@test.com",
        "username": "hacker",
        "role": "ADMIN",
    }
    response = client.post("/api/v1/users", json=payload, headers=candidate_headers)
    assert response.status_code == 403
