from datetime import datetime, date, time
import math
from typing import List, Optional
from fastapi import HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session, selectinload

from app.models.interview import (
    Interview,
    InterviewAssignment,
    InterviewFeedback,
    InterviewRound,
)
from app.models.job import CandidateProfile, JobApplication, JobPosting
from app.models.leave import Holiday, LeaveApplication, holiday_departments
from app.models.notification import Notification
from app.models.user import User, WorkingSchedule
from app.repositories.user_repository import UserRepository
from app.schemas.common import PageResponse
from app.schemas.interview import (
    CreateInterviewRoundRequest,
    InterviewDto,
    InterviewFeedbackDto,
    InterviewRoundDto,
    InterviewerAssignmentDto,
    RescheduleInterviewRequest,
    ScheduleInterviewRequest,
    SubmitFeedbackRequest,
)
from app.services.audit_service import AuditService


class InterviewService:
    def __init__(self, db: Session):
        self.db = db
        self.user_repo = UserRepository(db)

    def round_to_dto(self, round_obj: InterviewRound) -> InterviewRoundDto:
        return InterviewRoundDto(
            id=round_obj.id,
            jobId=round_obj.job_id,
            roundOrder=round_obj.round_order,
            name=round_obj.name,
            type=round_obj.type,
            description=round_obj.description,
            durationMinutes=round_obj.duration_minutes,
            passingScore=round_obj.passing_score,
        )

    def interview_to_dto(self, i: Interview) -> InterviewDto:
        assignments = [
            InterviewerAssignmentDto(
                interviewerId=a.interviewer.id,
                interviewerName=a.interviewer.full_name,
                interviewerEmail=a.interviewer.email,
                isLead=a.is_lead,
                status=a.status,
            )
            for a in i.assignments
        ]
        feedbacks = [
            InterviewFeedbackDto(
                id=f.id,
                interviewId=f.interview_id,
                interviewerId=f.interviewer.id,
                interviewerName=f.interviewer.full_name,
                technicalRating=f.technical_rating,
                communicationRating=f.communication_rating,
                problemSolvingRating=f.problem_solving_rating,
                culturalFitRating=f.cultural_fit_rating,
                overallRating=f.overall_rating,
                recommendation=f.recommendation,
                strengths=f.strengths,
                weaknesses=f.weaknesses,
                detailedNotes=f.detailed_notes,
                submittedAt=f.submitted_at,
            )
            for f in i.feedbacks
        ]

        return InterviewDto(
            id=i.id,
            applicationId=i.application.id,
            candidateName=i.application.candidate.full_name,
            candidateEmail=i.application.candidate.email,
            jobTitle=i.application.job.title,
            roundId=i.round.id,
            roundName=i.round.name,
            roundOrder=i.round.round_order,
            scheduledStartTime=i.scheduled_start_time,
            scheduledEndTime=i.scheduled_end_time,
            interviewType=i.interview_type,
            meetingLink=i.meeting_link,
            location=i.location,
            status=i.status,
            cancellationReason=i.cancellation_reason,
            rescheduledFromId=i.rescheduled_from_id,
            interviewers=assignments,
            feedbacks=feedbacks,
            createdAt=i.created_at,
        )

    # --- Rounds ---

    def create_round(
        self, job_id: int, request: CreateInterviewRoundRequest, actor: User
    ) -> InterviewRoundDto:
        job = (
            self.db.query(JobPosting)
            .filter(JobPosting.id == job_id, JobPosting.deleted_at.is_(None))
            .first()
        )
        if not job:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Job posting not found: {job_id}",
            )

        round_obj = InterviewRound(
            job_id=job.id,
            round_order=request.roundOrder,
            name=request.name.strip(),
            type=request.type,
            description=request.description,
            duration_minutes=request.durationMinutes,
            passing_score=request.passingScore,
        )
        self.db.add(round_obj)
        self.db.commit()
        self.db.refresh(round_obj)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="INTERVIEW_ROUND_CREATED",
            entity_type="ROUND",
            entity_id=round_obj.id,
            details={"roundName": round_obj.name, "jobId": job_id},
        )
        self.db.commit()

        return self.round_to_dto(round_obj)

    def get_rounds_for_job(self, job_id: int) -> List[InterviewRoundDto]:
        rounds = (
            self.db.query(InterviewRound)
            .filter(InterviewRound.job_id == job_id)
            .order_by(InterviewRound.round_order.asc())
            .all()
        )
        return [self.round_to_dto(r) for r in rounds]

    # --- Scheduling & Conflicts ---

    def schedule_interview(
        self, request: ScheduleInterviewRequest, actor: User
    ) -> InterviewDto:
        self._validate_timing(request.scheduledStartTime, request.scheduledEndTime)

        app = (
            self.db.query(JobApplication)
            .filter(JobApplication.id == request.applicationId, JobApplication.deleted_at.is_(None))
            .options(
                selectinload(JobApplication.job),
                selectinload(JobApplication.candidate).selectinload(CandidateProfile.user),
            )
            .first()
        )
        if not app:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Application not found: {request.applicationId}",
            )

        round_obj = self.db.get(InterviewRound, request.roundId)
        if not round_obj:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Interview round not found: {request.roundId}",
            )

        if app.job_id != round_obj.job_id:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Selected interview round does not belong to the job of this application",
            )

        # 1. Candidate Conflict Check
        if self._has_candidate_conflict(
            app.candidate_id, request.scheduledStartTime, request.scheduledEndTime
        ):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Candidate already has another interview scheduled during this time slot",
            )

        # 2. Validate All Assigned Interviewers
        interviewers: List[User] = []
        for interviewer_id in request.interviewerIds:
            interviewer = self.user_repo.get_by_id(interviewer_id)
            if not interviewer:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail=f"Interviewer not found: {interviewer_id}",
                )

            self._validate_interviewer_availability(
                interviewer, request.scheduledStartTime, request.scheduledEndTime
            )
            interviewers.add(interviewer) if hasattr(interviewers, "add") else interviewers.append(interviewer)

        interview = Interview(
            application_id=app.id,
            round_id=round_obj.id,
            scheduled_start_time=request.scheduledStartTime,
            scheduled_end_time=request.scheduledEndTime,
            interview_type=request.interviewType,
            meeting_link=request.meetingLink,
            location=request.location,
            status="SCHEDULED",
            created_by=actor.id,
        )
        self.db.add(interview)
        self.db.flush()

        lead_id = (
            request.leadInterviewerId
            if request.leadInterviewerId
            else (interviewers[0].id if interviewers else None)
        )

        for interviewer in interviewers:
            assignment = InterviewAssignment(
                interview_id=interview.id,
                interviewer_id=interviewer.id,
                is_lead=(interviewer.id == lead_id),
                status="ASSIGNED",
            )
            self.db.add(assignment)

            # Notification to interviewer
            notif = Notification(
                recipient_id=interviewer.id,
                type="INTERVIEW_SCHEDULED",
                title=f"New Interview Assigned: {round_obj.name}",
                message=f"You have been assigned to interview {app.candidate.full_name} on {request.scheduledStartTime}",
                reference_entity_type="INTERVIEW",
                reference_entity_id=interview.id,
            )
            self.db.add(notif)

        # Update application stage if APPLIED or SCREENING
        if app.status.upper() in {"APPLIED", "SCREENING"}:
            app.status = "INTERVIEWING"

        # Notification to candidate if registered user
        if app.candidate.user:
            candidate_notif = Notification(
                recipient_id=app.candidate.user.id,
                type="INTERVIEW_SCHEDULED",
                title=f"Interview Scheduled: {round_obj.name}",
                message=f"Your interview for {app.job.title} has been scheduled for {request.scheduledStartTime}",
                reference_entity_type="INTERVIEW",
                reference_entity_id=interview.id,
            )
            self.db.add(candidate_notif)

        self.db.commit()

        # Re-fetch with eager loaded relationships
        loaded_interview = (
            self.db.query(Interview)
            .filter(Interview.id == interview.id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
                selectinload(Interview.feedbacks).selectinload(InterviewFeedback.interviewer),
            )
            .first()
        )

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="INTERVIEW_SCHEDULED",
            entity_type="INTERVIEW",
            entity_id=loaded_interview.id,
            details={"candidate": app.candidate.email, "startTime": str(request.scheduledStartTime)},
        )
        self.db.commit()

        return self.interview_to_dto(loaded_interview)

    def reschedule_interview(
        self, interview_id: int, request: RescheduleInterviewRequest, actor: User
    ) -> InterviewDto:
        self._validate_timing(request.newStartTime, request.newEndTime)

        existing = (
            self.db.query(Interview)
            .filter(Interview.id == interview_id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
            )
            .first()
        )
        if not existing:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Interview not found: {interview_id}",
            )

        if existing.status.upper() in {"COMPLETED", "CANCELLED"}:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Cannot reschedule an interview with status: {existing.status}",
            )

        # Candidate conflict check
        if self._has_candidate_conflict(
            existing.application.candidate_id, request.newStartTime, request.newEndTime, exclude_id=existing.id
        ):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Candidate has an interview conflict during the new time slot",
            )

        # Validate existing assigned interviewers against new slot
        for a in existing.assignments:
            self._validate_interviewer_availability(
                a.interviewer, request.newStartTime, request.newEndTime, exclude_id=existing.id
            )

        existing.status = "RESCHEDULED"
        existing.cancellation_reason = request.reason

        rescheduled = Interview(
            application_id=existing.application_id,
            round_id=existing.round_id,
            scheduled_start_time=request.newStartTime,
            scheduled_end_time=request.newEndTime,
            interview_type=existing.interview_type,
            meeting_link=request.newMeetingLink or existing.meeting_link,
            location=existing.location,
            status="SCHEDULED",
            rescheduled_from_id=existing.id,
            created_by=actor.id,
        )
        self.db.add(rescheduled)
        self.db.flush()

        for old_a in existing.assignments:
            new_a = InterviewAssignment(
                interview_id=rescheduled.id,
                interviewer_id=old_a.interviewer_id,
                is_lead=old_a.is_lead,
                status="ASSIGNED",
            )
            self.db.add(new_a)

            notif = Notification(
                recipient_id=old_a.interviewer_id,
                type="INTERVIEW_RESCHEDULED",
                title=f"Interview Rescheduled: {existing.round.name}",
                message=f"Interview with {existing.application.candidate.full_name} was moved to {request.newStartTime}. Reason: {request.reason}",
                reference_entity_type="INTERVIEW",
                reference_entity_id=rescheduled.id,
            )
            self.db.add(notif)

        self.db.commit()

        loaded = (
            self.db.query(Interview)
            .filter(Interview.id == rescheduled.id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
                selectinload(Interview.feedbacks).selectinload(InterviewFeedback.interviewer),
            )
            .first()
        )

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="INTERVIEW_RESCHEDULED",
            entity_type="INTERVIEW",
            entity_id=loaded.id,
            details={"oldInterviewId": existing.id, "newStartTime": str(request.newStartTime)},
        )
        self.db.commit()

        return self.interview_to_dto(loaded)

    def cancel_interview(self, interview_id: int, reason: str, actor: User) -> None:
        interview = (
            self.db.query(Interview)
            .filter(Interview.id == interview_id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
            )
            .first()
        )
        if not interview:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Interview not found: {interview_id}",
            )

        interview.status = "CANCELLED"
        interview.cancellation_reason = reason

        for a in interview.assignments:
            notif = Notification(
                recipient_id=a.interviewer_id,
                type="INTERVIEW_CANCELLED",
                title=f"Interview Cancelled: {interview.round.name}",
                message=f"Interview with {interview.application.candidate.full_name} has been cancelled. Reason: {reason}",
                reference_entity_type="INTERVIEW",
                reference_entity_id=interview.id,
            )
            self.db.add(notif)

        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="INTERVIEW_CANCELLED",
            entity_type="INTERVIEW",
            entity_id=interview.id,
            details={"reason": reason},
        )
        self.db.commit()

    def get_my_assigned_interviews(
        self, interviewer: User, page: int = 0, size: int = 10
    ) -> PageResponse[InterviewDto]:
        stmt = (
            select(Interview)
            .join(Interview.assignments)
            .where(InterviewAssignment.interviewer_id == interviewer.id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
                selectinload(Interview.feedbacks).selectinload(InterviewFeedback.interviewer),
            )
            .order_by(Interview.scheduled_start_time.asc())
        )

        count_stmt = (
            select(func.count(Interview.id))
            .join(Interview.assignments)
            .where(InterviewAssignment.interviewer_id == interviewer.id)
        )
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        interviews = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.interview_to_dto(i) for i in interviews],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def get_candidate_interviews(
        self, candidate_user: User, page: int = 0, size: int = 10
    ) -> PageResponse[InterviewDto]:
        stmt = (
            select(Interview)
            .join(Interview.application)
            .join(JobApplication.candidate)
            .where(CandidateProfile.user_id == candidate_user.id)
            .options(
                selectinload(Interview.application).selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(Interview.application).selectinload(JobApplication.candidate),
                selectinload(Interview.round),
                selectinload(Interview.assignments).selectinload(InterviewAssignment.interviewer),
                selectinload(Interview.feedbacks).selectinload(InterviewFeedback.interviewer),
            )
            .order_by(Interview.scheduled_start_time.asc())
        )

        count_stmt = (
            select(func.count(Interview.id))
            .join(Interview.application)
            .join(JobApplication.candidate)
            .where(CandidateProfile.user_id == candidate_user.id)
        )
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        interviews = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.interview_to_dto(i) for i in interviews],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    # --- Feedback & Blind Evaluation ---

    def submit_feedback(
        self, interview_id: int, request: SubmitFeedbackRequest, interviewer: User
    ) -> InterviewFeedbackDto:
        interview = (
            self.db.query(Interview)
            .filter(Interview.id == interview_id)
            .options(selectinload(Interview.assignments))
            .first()
        )
        if not interview:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Interview not found: {interview_id}",
            )

        role_name = interviewer.role.name.upper() if interviewer.role else ""
        is_assigned = any(a.interviewer_id == interviewer.id for a in interview.assignments)
        if not is_assigned and role_name != "ADMIN":
            raise HTTPException(
                status_code=status.HTTP_403_FORBIDDEN,
                detail="You are not an assigned interviewer for this interview session",
            )

        existing_feedback = (
            self.db.query(InterviewFeedback)
            .filter(
                InterviewFeedback.interview_id == interview_id,
                InterviewFeedback.interviewer_id == interviewer.id,
            )
            .first()
        )
        if existing_feedback:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="You have already submitted evaluation feedback for this interview",
            )

        feedback = InterviewFeedback(
            interview_id=interview.id,
            interviewer_id=interviewer.id,
            technical_rating=request.technicalRating,
            communication_rating=request.communicationRating,
            problem_solving_rating=request.problemSolvingRating,
            cultural_fit_rating=request.culturalFitRating,
            overall_rating=request.overallRating,
            recommendation=request.recommendation.upper(),
            strengths=request.strengths,
            weaknesses=request.weaknesses,
            detailed_notes=request.detailedNotes,
            is_submitted=True,
        )
        self.db.add(feedback)
        self.db.flush()

        # Check if all assigned interviewers submitted
        total_assignments = len(interview.assignments)
        total_feedbacks = (
            self.db.scalar(
                select(func.count(InterviewFeedback.id)).where(
                    InterviewFeedback.interview_id == interview_id
                )
            )
            or 0
        )
        if total_feedbacks >= total_assignments and interview.status != "COMPLETED":
            interview.status = "COMPLETED"

        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=interviewer.id,
            actor_username=interviewer.username,
            actor_role=role_name,
            action="FEEDBACK_SUBMITTED",
            entity_type="INTERVIEW_FEEDBACK",
            entity_id=feedback.id,
            details={"interviewId": interview_id, "overallRating": str(feedback.overall_rating)},
        )
        self.db.commit()

        return InterviewFeedbackDto(
            id=feedback.id,
            interviewId=feedback.interview_id,
            interviewerId=interviewer.id,
            interviewerName=interviewer.full_name,
            technicalRating=feedback.technical_rating,
            communicationRating=feedback.communication_rating,
            problemSolvingRating=feedback.problem_solving_rating,
            culturalFitRating=feedback.cultural_fit_rating,
            overallRating=feedback.overall_rating,
            recommendation=feedback.recommendation,
            strengths=feedback.strengths,
            weaknesses=feedback.weaknesses,
            detailedNotes=feedback.detailed_notes,
            submittedAt=feedback.submitted_at,
        )

    def get_feedback_for_interview(
        self, interview_id: int, actor: User
    ) -> List[InterviewFeedbackDto]:
        role_name = actor.role.name.upper() if actor.role else ""

        # Blind Evaluation Rule: Interviewer cannot see other feedback until their own is submitted!
        if role_name == "INTERVIEWER":
            has_submitted = (
                self.db.scalar(
                    select(func.count(InterviewFeedback.id)).where(
                        InterviewFeedback.interview_id == interview_id,
                        InterviewFeedback.interviewer_id == actor.id,
                    )
                )
                or 0
            ) > 0
            if not has_submitted:
                raise HTTPException(
                    status_code=status.HTTP_403_FORBIDDEN,
                    detail="You must submit your own feedback scorecard before viewing candidate evaluation notes",
                )

        feedbacks = (
            self.db.query(InterviewFeedback)
            .filter(InterviewFeedback.interview_id == interview_id)
            .options(selectinload(InterviewFeedback.interviewer))
            .all()
        )

        return [
            InterviewFeedbackDto(
                id=f.id,
                interviewId=f.interview_id,
                interviewerId=f.interviewer.id,
                interviewerName=f.interviewer.full_name,
                technicalRating=f.technical_rating,
                communicationRating=f.communication_rating,
                problemSolvingRating=f.problem_solving_rating,
                culturalFitRating=f.cultural_fit_rating,
                overallRating=f.overall_rating,
                recommendation=f.recommendation,
                strengths=f.strengths,
                weaknesses=f.weaknesses,
                detailedNotes=f.detailed_notes,
                submittedAt=f.submitted_at,
            )
            for f in feedbacks
        ]

    # --- Conflict Check Helpers ---

    def _validate_timing(self, start: datetime, end: datetime) -> None:
        if not start or not end:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Interview start and end timestamps are required",
            )
        if start >= end:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Interview scheduled start time must be before end time",
            )

    def _has_candidate_conflict(
        self, candidate_id: int, start: datetime, end: datetime, exclude_id: Optional[int] = None
    ) -> bool:
        stmt = (
            select(Interview)
            .join(Interview.application)
            .where(
                JobApplication.candidate_id == candidate_id,
                Interview.status.not_in(["CANCELLED", "RESCHEDULED"]),
                Interview.scheduled_start_time < end,
                Interview.scheduled_end_time > start,
            )
        )
        if exclude_id:
            stmt = stmt.where(Interview.id != exclude_id)
        return (self.db.scalar(select(func.count()).select_from(stmt.subquery())) or 0) > 0

    def _validate_interviewer_availability(
        self, interviewer: User, start: datetime, end: datetime, exclude_id: Optional[int] = None
    ) -> None:
        interviewer_id = interviewer.id
        interview_date = start.date()

        # 1. Overlapping Interview
        stmt = (
            select(Interview)
            .join(Interview.assignments)
            .where(
                InterviewAssignment.interviewer_id == interviewer_id,
                Interview.status.not_in(["CANCELLED", "RESCHEDULED"]),
                Interview.scheduled_start_time < end,
                Interview.scheduled_end_time > start,
            )
        )
        if exclude_id:
            stmt = stmt.where(Interview.id != exclude_id)
        if (self.db.scalar(select(func.count()).select_from(stmt.subquery())) or 0) > 0:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Interviewer {interviewer.full_name} has an overlapping interview scheduled",
            )

        # 2. Company Holiday
        dept_id = interviewer.department_id
        holiday_stmt = (
            select(Holiday)
            .where(
                Holiday.holiday_date == interview_date,
                or_(
                    Holiday.applies_to_all.is_(True),
                    Holiday.id.in_(
                        select(holiday_departments.c.holiday_id).where(
                            holiday_departments.c.department_id == dept_id
                        )
                    )
                    if dept_id
                    else False,
                ),
            )
        )
        if (self.db.scalar(select(func.count()).select_from(holiday_stmt.subquery())) or 0) > 0:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Date {interview_date} is an official company holiday for {interviewer.full_name}",
            )

        # 3. Approved Leave
        leave_stmt = (
            select(LeaveApplication)
            .where(
                LeaveApplication.user_id == interviewer_id,
                LeaveApplication.status == "APPROVED",
                LeaveApplication.start_date <= interview_date,
                LeaveApplication.end_date >= interview_date,
            )
        )
        if (self.db.scalar(select(func.count()).select_from(leave_stmt.subquery())) or 0) > 0:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Interviewer {interviewer.full_name} is on approved leave on {interview_date}",
            )

        # 4. Working Schedule
        day_of_week = interview_date.isoweekday()  # 1=Mon, 7=Sun
        schedule = (
            self.db.query(WorkingSchedule)
            .filter(
                WorkingSchedule.user_id == interviewer_id,
                WorkingSchedule.day_of_week == day_of_week,
            )
            .first()
        )
        if schedule:
            if not schedule.is_working_day:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"{interview_date.strftime('%A')} is marked as a non-working day for {interviewer.full_name}",
                )
            if start.time() < schedule.start_time or end.time() > schedule.end_time:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail=f"Interview time ({start.time()}-{end.time()}) falls outside working hours ({schedule.start_time}-{schedule.end_time}) for {interviewer.full_name}",
                )
