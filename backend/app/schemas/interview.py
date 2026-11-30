from datetime import datetime
from decimal import Decimal
from typing import List, Optional
from pydantic import BaseModel, ConfigDict, Field


class CreateInterviewRoundRequest(BaseModel):
    roundOrder: int
    name: str
    type: str = "ONLINE"
    description: Optional[str] = None
    durationMinutes: int = 60
    passingScore: Optional[Decimal] = None


class InterviewRoundDto(BaseModel):
    id: int
    jobId: int
    roundOrder: int
    name: str
    type: str
    description: Optional[str] = None
    durationMinutes: int
    passingScore: Optional[Decimal] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class ScheduleInterviewRequest(BaseModel):
    applicationId: int
    roundId: int
    scheduledStartTime: datetime
    scheduledEndTime: datetime
    interviewType: str = "ONLINE"
    meetingLink: Optional[str] = None
    location: Optional[str] = None
    interviewerIds: List[int]
    leadInterviewerId: Optional[int] = None


class RescheduleInterviewRequest(BaseModel):
    newStartTime: datetime
    newEndTime: datetime
    newMeetingLink: Optional[str] = None
    reason: str


class SubmitFeedbackRequest(BaseModel):
    technicalRating: Decimal
    communicationRating: Decimal
    problemSolvingRating: Decimal
    culturalFitRating: Decimal
    overallRating: Decimal
    recommendation: str
    strengths: Optional[str] = None
    weaknesses: Optional[str] = None
    detailedNotes: str


class InterviewFeedbackDto(BaseModel):
    id: int
    interviewId: int
    interviewerId: int
    interviewerName: str
    technicalRating: Decimal
    communicationRating: Decimal
    problemSolvingRating: Decimal
    culturalFitRating: Decimal
    overallRating: Decimal
    recommendation: str
    strengths: Optional[str] = None
    weaknesses: Optional[str] = None
    detailedNotes: str
    submittedAt: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class InterviewerAssignmentDto(BaseModel):
    interviewerId: int
    interviewerName: str
    interviewerEmail: str
    isLead: bool
    status: str

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)


class InterviewDto(BaseModel):
    id: int
    applicationId: int
    candidateName: str
    candidateEmail: str
    jobTitle: str
    roundId: int
    roundName: str
    roundOrder: int
    scheduledStartTime: datetime
    scheduledEndTime: datetime
    interviewType: str
    meetingLink: Optional[str] = None
    location: Optional[str] = None
    status: str
    cancellationReason: Optional[str] = None
    rescheduledFromId: Optional[int] = None
    interviewers: List[InterviewerAssignmentDto] = []
    feedbacks: List[InterviewFeedbackDto] = []
    createdAt: Optional[datetime] = None

    model_config = ConfigDict(populate_by_name=True, from_attributes=True)
