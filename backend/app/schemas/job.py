from datetime import datetime
from decimal import Decimal
from typing import Optional
from pydantic import BaseModel, ConfigDict, EmailStr, Field


class CreateJobRequest(BaseModel):
    title: str
    departmentId: int
    location: str
    employmentType: str = "FULL_TIME"
    experienceLevel: str
    salaryMin: Optional[Decimal] = None
    salaryMax: Optional[Decimal] = None
    currency: str = "USD"
    description: str
    requirements: str


class UpdateJobRequest(BaseModel):
    title: str
    departmentId: Optional[int] = None
    location: Optional[str] = None
    employmentType: Optional[str] = None
    experienceLevel: Optional[str] = None
    salaryMin: Optional[Decimal] = None
    salaryMax: Optional[Decimal] = None
    currency: Optional[str] = None
    description: Optional[str] = None
    requirements: Optional[str] = None
    status: Optional[str] = None


class JobPostingDto(BaseModel):
    id: int
    title: str
    departmentId: int
    departmentName: str
    location: str
    employmentType: str
    experienceLevel: str
    salaryMin: Optional[Decimal] = None
    salaryMax: Optional[Decimal] = None
    currency: str
    description: str
    requirements: str
    status: str
    postedByName: Optional[str] = None
    publishedAt: Optional[datetime] = None
    closedAt: Optional[datetime] = None
    createdAt: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class ApplyJobRequest(BaseModel):
    firstName: str
    lastName: str
    email: EmailStr
    phone: Optional[str] = None
    currentCompany: Optional[str] = None
    currentTitle: Optional[str] = None
    experienceYears: Optional[Decimal] = None
    resumeUrl: Optional[str] = None
    resumeFilename: Optional[str] = None
    skillsSummary: Optional[str] = None
    linkedinUrl: Optional[str] = None
    coverLetter: Optional[str] = None


class JobApplicationDto(BaseModel):
    id: int
    jobId: int
    jobTitle: str
    departmentName: str
    candidateId: int
    candidateName: str
    candidateEmail: str
    status: str
    resumeUrl: Optional[str] = None
    coverLetter: Optional[str] = None
    rejectionReason: Optional[str] = None
    appliedAt: Optional[datetime] = None
    createdAt: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)
