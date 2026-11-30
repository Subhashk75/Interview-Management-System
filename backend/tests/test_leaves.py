from datetime import date, timedelta
import pytest
from app.models.user import Department, User

def test_holiday_creation_and_listing(client, hr_headers, db_session):
    eng = db_session.query(Department).filter(Department.code == "ENG").first()
    next_friday = date.today() + timedelta((4 - date.today().weekday()) % 7 + 7)
    payload = {
        "name": "Tech Innovation Day",
        "holidayDate": next_friday.isoformat(),
        "isRecurring": False,
        "appliesToAll": False,
        "departmentIds": [eng.id],
    }
    response = client.post("/api/v1/leaves/holidays", json=payload, headers=hr_headers)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["name"] == "Tech Innovation Day"

    # List holidays
    list_resp = client.get(f"/api/v1/leaves/holidays?year={next_friday.year}", headers=hr_headers)
    assert list_resp.status_code == 200
    assert any(h["name"] == "Tech Innovation Day" for h in list_resp.json()["data"])


def test_leave_application_working_days_calculation_and_decision(
    client, interviewer_headers, hr_headers
):
    # Apply for 3 days leave next week (Monday to Wednesday)
    next_monday = date.today() + timedelta((0 - date.today().weekday()) % 7 + 7)
    next_wednesday = next_monday + timedelta(days=2)

    payload = {
        "leaveType": "ANNUAL",
        "startDate": next_monday.isoformat(),
        "endDate": next_wednesday.isoformat(),
        "reason": "Personal vacation",
    }
    response = client.post("/api/v1/leaves/applications", json=payload, headers=interviewer_headers)
    assert response.status_code == 201
    data = response.json()
    assert data["success"] is True
    assert data["data"]["status"] == "PENDING"
    # Mon, Tue, Wed = 3 working days
    assert float(data["data"]["totalDays"]) == 3.0
    leave_id = data["data"]["id"]

    # Interviewer views personal leave history
    my_leaves = client.get("/api/v1/leaves/applications/my", headers=interviewer_headers)
    assert my_leaves.status_code == 200
    assert any(l["id"] == leave_id for l in my_leaves.json()["data"]["content"])

    # HR approves the leave
    decision_payload = {
        "approve": True,
        "remarks": "Enjoy your time off!",
    }
    dec_resp = client.post(
        f"/api/v1/leaves/applications/{leave_id}/decision",
        json=decision_payload,
        headers=hr_headers,
    )
    assert dec_resp.status_code == 200
    assert dec_resp.json()["data"]["status"] == "APPROVED"
