import pytest
from app.models.user import User

def test_login_success(client):
    response = client.post(
        "/api/v1/auth/login",
        json={"email": "admin@test.com", "password": "TestPassword123!"},
    )
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert "accessToken" in data["data"]
    assert data["data"]["user"]["email"] == "admin@test.com"
    assert data["data"]["user"]["role"] == "ADMIN"
    # Verify HTTP-only refresh cookie
    assert "ims_refresh_token" in response.cookies


def test_login_invalid_password(client):
    response = client.post(
        "/api/v1/auth/login",
        json={"email": "admin@test.com", "password": "WrongPassword!"},
    )
    assert response.status_code == 401
    data = response.json()
    assert data["success"] is False
    assert data["errorCode"] == "UNAUTHORIZED"


def test_candidate_signup_success(client):
    payload = {
        "fullName": "Jane Doe",
        "username": "janedoe",
        "email": "janedoe@test.com",
        "phone": "+1234567890",
        "password": "Password123!",
        "confirmPassword": "Password123!",
        "termsAccepted": True,
    }
    response = client.post("/api/v1/auth/signup", json=payload)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["email"] == "janedoe@test.com"
    assert data["data"]["role"] == "CANDIDATE"


def test_candidate_signup_duplicate_email(client):
    payload = {
        "fullName": "Jane Doe",
        "username": "janedoe_dup",
        "email": "janedoe@test.com",
        "phone": "+1234567890",
        "password": "Password123!",
        "confirmPassword": "Password123!",
        "termsAccepted": True,
    }
    response = client.post("/api/v1/auth/signup", json=payload)
    assert response.status_code in [400, 409]


def test_get_current_user_me(client, admin_headers):
    response = client.get("/api/v1/auth/me", headers=admin_headers)
    assert response.status_code == 200
    data = response.json()
    assert data["success"] is True
    assert data["data"]["email"] == "admin@test.com"
    assert data["data"]["role"] == "ADMIN"


def test_change_password(client, candidate_headers):
    payload = {
        "currentPassword": "TestPassword123!",
        "newPassword": "NewPassword123!",
        "confirmPassword": "NewPassword123!",
    }
    response = client.post("/api/v1/auth/change-password", json=payload, headers=candidate_headers)
    assert response.status_code == 200
    assert response.json()["success"] is True

    # Verify candidate can log in with new password
    login_resp = client.post(
        "/api/v1/auth/login",
        json={"email": "candidate@test.com", "password": "NewPassword123!"},
    )
    assert login_resp.status_code == 200


def test_forgot_password_and_reset(client, db_session):
    # 1. Request forgot password
    resp = client.post("/api/v1/auth/forgot-password", json={"email": "hr@test.com"})
    assert resp.status_code == 200
    assert "password reset" in resp.json()["message"].lower()

    # 2. Reset password with invalid token returns 400
    reset_resp = client.post(
        "/api/v1/auth/reset-password",
        json={
            "token": "invalid_or_expired_token_12345",
            "newPassword": "ResetPassword123!",
            "confirmPassword": "ResetPassword123!",
        },
    )
    assert reset_resp.status_code == 400


def test_refresh_token_and_logout(client):
    # 1. Login to get cookie
    login_resp = client.post(
        "/api/v1/auth/login",
        json={"email": "admin@test.com", "password": "TestPassword123!"},
    )
    assert login_resp.status_code == 200
    refresh_cookie = login_resp.cookies.get("ims_refresh_token")
    assert refresh_cookie is not None

    # 2. Refresh token
    client.cookies.set("ims_refresh_token", refresh_cookie)
    refresh_resp = client.post("/api/v1/auth/refresh")
    assert refresh_resp.status_code == 200
    assert "accessToken" in refresh_resp.json()["data"]

    # 3. Logout
    logout_resp = client.post("/api/v1/auth/logout")
    assert logout_resp.status_code == 200
