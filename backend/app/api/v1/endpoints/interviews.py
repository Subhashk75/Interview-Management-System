from typing import List, Optional
from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy.orm import Session

from app.core.dependencies import get_current_user, require_roles
from app.core.permissions import (
    require_admin,
    require_hr_or_admin,
    require_interviewer_or_above,
)
from app.database.session import get_db
from app.models.user import User
from app.schemas.common import ApiResponse, PageResponse
from app.schemas.interview import (
    CreateInterviewRoundRequest,
    InterviewDto,
    InterviewFeedbackDto,
    InterviewRoundDto,
    RescheduleInterviewRequest,
    ScheduleInterviewRequest,
    SubmitFeedbackRequest,
)
from app.services.interview_service import InterviewService

router = APIRouter(prefix="/interviews", tags=["Interview Scheduling & Evaluation"])


@router.post(
    "/rounds/{job_id}",
    response_model=ApiResponse[InterviewRoundDto],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_hr_or_admin)],
)
def create_round(
    job_id: int,
    request: CreateInterviewRoundRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    round_obj = service.create_round(job_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Interview round created successfully",
        data=round_obj,
    )


@router.get(
    "/rounds/{job_id}",
    response_model=ApiResponse[List[InterviewRoundDto]],
)
def get_rounds_for_job(
    job_id: int,
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    rounds = service.get_rounds_for_job(job_id)
    return ApiResponse(
        success=True,
        message="Rounds retrieved successfully",
        data=rounds,
    )


@router.post(
    "/schedule",
    response_model=ApiResponse[InterviewDto],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_hr_or_admin)],
)
def schedule_interview(
    request: ScheduleInterviewRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    interview = service.schedule_interview(request, current_user)
    return ApiResponse(
        success=True,
        message="Interview scheduled successfully",
        data=interview,
    )


@router.post(
    "/{interview_id}/reschedule",
    response_model=ApiResponse[InterviewDto],
    dependencies=[Depends(require_hr_or_admin)],
)
def reschedule_interview(
    interview_id: int,
    request: RescheduleInterviewRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    rescheduled = service.reschedule_interview(interview_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Interview rescheduled successfully",
        data=rescheduled,
    )


@router.post(
    "/{interview_id}/cancel",
    response_model=ApiResponse[None],
    dependencies=[Depends(require_hr_or_admin)],
)
def cancel_interview(
    interview_id: int,
    reason: str = Query(...),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    service.cancel_interview(interview_id, reason, current_user)
    return ApiResponse(
        success=True,
        message="Interview cancelled successfully",
        data=None,
    )


@router.get(
    "/my-assigned",
    response_model=ApiResponse[PageResponse[InterviewDto]],
    dependencies=[Depends(require_interviewer_or_above)],
)
def get_my_assigned_interviews(
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    interviews = service.get_my_assigned_interviews(current_user, page=page, size=size)
    return ApiResponse(
        success=True,
        message="Assigned interviews retrieved successfully",
        data=interviews,
    )


@router.get(
    "/my-candidate-interviews",
    response_model=ApiResponse[PageResponse[InterviewDto]],
    dependencies=[Depends(require_roles("CANDIDATE"))],
)
def get_candidate_interviews(
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    interviews = service.get_candidate_interviews(current_user, page=page, size=size)
    return ApiResponse(
        success=True,
        message="Candidate interviews retrieved successfully",
        data=interviews,
    )


@router.post(
    "/{interview_id}/feedback",
    response_model=ApiResponse[InterviewFeedbackDto],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_roles("INTERVIEWER", "ADMIN"))],
)
def submit_feedback(
    interview_id: int,
    request: SubmitFeedbackRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    feedback = service.submit_feedback(interview_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Feedback submitted successfully",
        data=feedback,
    )


@router.get(
    "/{interview_id}/feedback",
    response_model=ApiResponse[List[InterviewFeedbackDto]],
    dependencies=[Depends(require_interviewer_or_above)],
)
def get_feedback_for_interview(
    interview_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = InterviewService(db)
    feedbacks = service.get_feedback_for_interview(interview_id, current_user)
    return ApiResponse(
        success=True,
        message="Interview scorecards retrieved successfully",
        data=feedbacks,
    )
