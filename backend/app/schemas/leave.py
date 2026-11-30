from datetime import date, datetime
from decimal import Decimal
from typing import List, Optional
from pydantic import BaseModel, ConfigDict, Field


class HolidayRequest(BaseModel):
    name: str
    holidayDate: date
    isRecurring: bool = False
    appliesToAll: bool = True
    departmentIds: Optional[List[int]] = None


class HolidayDto(BaseModel):
    id: int
    name: str
    holidayDate: date
    isRecurring: bool
    appliesToAll: bool
    departmentNames: List[str] = []

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class LeaveApplicationRequest(BaseModel):
    leaveType: str
    startDate: date
    endDate: date
    reason: str


class LeaveApprovalDto(BaseModel):
    id: int
    approverId: int
    approverName: str
    status: str
    remarks: Optional[str] = None
    stepNumber: int
    actionTimestamp: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class LeaveApplicationDto(BaseModel):
    id: int
    userId: int
    employeeName: str
    employeeEmail: str
    departmentName: Optional[str] = None
    leaveType: str
    startDate: date
    endDate: date
    totalDays: Decimal
    reason: str
    status: str
    createdAt: Optional[datetime] = None
    approvals: List[LeaveApprovalDto] = []

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class LeaveApprovalRequest(BaseModel):
    approve: bool
    remarks: Optional[str] = None
