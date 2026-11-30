from datetime import date, datetime
from typing import List, Optional
from pydantic import BaseModel, ConfigDict, EmailStr, Field


class UserDto(BaseModel):
    id: int
    username: str
    fullName: str
    email: str
    role: str
    departmentId: Optional[int] = None
    departmentName: Optional[str] = None
    designation: Optional[str] = None
    employmentType: str = "FULL_TIME"
    phone: Optional[str] = None
    status: str
    mustChangePassword: bool = False
    requiresPasswordChange: bool = False
    joiningDate: Optional[date] = None
    createdAt: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class CreateUserRequest(BaseModel):
    username: str
    fullName: str
    email: EmailStr
    role: str
    departmentId: Optional[int] = None
    designation: Optional[str] = None
    employmentType: Optional[str] = "FULL_TIME"
    phone: Optional[str] = None
    joiningDate: Optional[date] = None


class CreatedUserResponse(BaseModel):
    user: UserDto


class UpdateUserRequest(BaseModel):
    fullName: str
    departmentId: Optional[int] = None
    designation: Optional[str] = None
    employmentType: Optional[str] = None
    phone: Optional[str] = None
    joiningDate: Optional[date] = None


class UpdateUserStatusRequest(BaseModel):
    status: str


class UserMetricsResponse(BaseModel):
    totalUsers: int
    activeUsers: int
    hrCount: int
    interviewerCount: int
    managerCount: int
    candidateCount: int
