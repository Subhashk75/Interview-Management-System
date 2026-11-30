from datetime import datetime, timezone
import math
from typing import Optional
from fastapi import HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session, selectinload

from app.models.job import CandidateProfile, JobApplication, JobPosting
from app.models.user import Department, User
from app.repositories.user_repository import UserRepository
from app.schemas.common import PageResponse
from app.schemas.job import (
    ApplyJobRequest,
    CreateJobRequest,
    JobApplicationDto,
    JobPostingDto,
    UpdateJobRequest,
)
from app.services.audit_service import AuditService


class JobService:
    def __init__(self, db: Session):
        self.db = db
        self.user_repo = UserRepository(db)

    def job_to_dto(self, job: JobPosting) -> JobPostingDto:
        return JobPostingDto(
            id=job.id,
            title=job.title,
            departmentId=job.department.id,
            departmentName=job.department.name,
            location=job.location,
            employmentType=job.employment_type,
            experienceLevel=job.experience_level,
            salaryMin=job.salary_min,
            salaryMax=job.salary_max,
            currency=job.currency,
            description=job.description,
            requirements=job.requirements,
            status=job.status,
            postedByName=job.creator.full_name if job.creator else None,
            publishedAt=job.published_at,
            closedAt=job.closed_at,
            createdAt=job.created_at,
        )

    def application_to_dto(self, app: JobApplication) -> JobApplicationDto:
        return JobApplicationDto(
            id=app.id,
            jobId=app.job.id,
            jobTitle=app.job.title,
            departmentName=app.job.department.name,
            candidateId=app.candidate.id,
            candidateName=app.candidate.full_name,
            candidateEmail=app.candidate.email,
            status=app.status,
            resumeUrl=app.resume_url,
            coverLetter=app.cover_letter,
            rejectionReason=app.rejection_reason,
            appliedAt=app.applied_at,
            createdAt=app.created_at,
        )

    def create_job(self, request: CreateJobRequest, actor: User) -> JobPostingDto:
        department = self.user_repo.get_department_by_id(request.departmentId)
        if not department:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Department not found with id: {request.departmentId}",
            )

        job = JobPosting(
            title=request.title.strip(),
            department_id=department.id,
            location=request.location.strip(),
            employment_type=request.employmentType,
            experience_level=request.experienceLevel,
            salary_min=request.salaryMin,
            salary_max=request.salaryMax,
            currency=request.currency,
            description=request.description,
            requirements=request.requirements,
            status="DRAFT",
            posted_by=actor.id,
        )
        self.db.add(job)
        self.db.commit()
        self.db.refresh(job)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="JOB_CREATED",
            entity_type="JOB",
            entity_id=job.id,
            details={"title": job.title, "department": department.name},
        )
        self.db.commit()

        return self.job_to_dto(job)

    def update_job(self, job_id: int, request: UpdateJobRequest, actor: User) -> JobPostingDto:
        job = (
            self.db.query(JobPosting)
            .filter(JobPosting.id == job_id, JobPosting.deleted_at.is_(None))
            .options(selectinload(JobPosting.department), selectinload(JobPosting.creator))
            .first()
        )
        if not job:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Job posting not found: {job_id}",
            )

        job.title = request.title.strip()
        if request.departmentId is not None:
            department = self.user_repo.get_department_by_id(request.departmentId)
            if not department:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail=f"Department not found with id: {request.departmentId}",
                )
            job.department_id = department.id

        if request.location is not None:
            job.location = request.location
        if request.employmentType is not None:
            job.employment_type = request.employmentType
        if request.experienceLevel is not None:
            job.experience_level = request.experienceLevel
        if request.salaryMin is not None:
            job.salary_min = request.salaryMin
        if request.salaryMax is not None:
            job.salary_max = request.salaryMax
        if request.currency is not None:
            job.currency = request.currency
        if request.description is not None:
            job.description = request.description
        if request.requirements is not None:
            job.requirements = request.requirements

        if request.status is not None:
            new_status = request.status.upper()
            now = datetime.now(timezone.utc)
            if new_status == "PUBLISHED" and not job.published_at:
                job.published_at = now
            elif new_status == "CLOSED" and not job.closed_at:
                job.closed_at = now
            job.status = new_status

        self.db.commit()
        self.db.refresh(job)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="JOB_UPDATED",
            entity_type="JOB",
            entity_id=job.id,
            details={"title": job.title, "status": job.status},
        )
        self.db.commit()

        return self.job_to_dto(job)

    def get_public_jobs(self, page: int = 0, size: int = 10) -> PageResponse[JobPostingDto]:
        stmt = (
            select(JobPosting)
            .where(JobPosting.status == "PUBLISHED", JobPosting.deleted_at.is_(None))
            .options(selectinload(JobPosting.department), selectinload(JobPosting.creator))
            .order_by(JobPosting.published_at.desc())
        )

        count_stmt = select(func.count(JobPosting.id)).where(
            JobPosting.status == "PUBLISHED", JobPosting.deleted_at.is_(None)
        )
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        jobs = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.job_to_dto(j) for j in jobs],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def search_jobs(
        self,
        status: Optional[str] = None,
        department_id: Optional[int] = None,
        search: Optional[str] = None,
        page: int = 0,
        size: int = 10,
    ) -> PageResponse[JobPostingDto]:
        stmt = (
            select(JobPosting)
            .where(JobPosting.deleted_at.is_(None))
            .options(selectinload(JobPosting.department), selectinload(JobPosting.creator))
        )

        if status:
            stmt = stmt.where(func.upper(JobPosting.status) == status.strip().upper())
        if department_id:
            stmt = stmt.where(JobPosting.department_id == department_id)
        if search:
            term = f"%{search.strip().lower()}%"
            stmt = stmt.where(
                or_(
                    func.lower(JobPosting.title).like(term),
                    func.lower(JobPosting.location).like(term),
                    func.lower(JobPosting.description).like(term),
                )
            )

        count_stmt = select(func.count()).select_from(stmt.subquery())
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.order_by(JobPosting.created_at.desc()).offset(page * size).limit(size)
        jobs = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.job_to_dto(j) for j in jobs],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def get_job_by_id(self, job_id: int) -> JobPostingDto:
        job = (
            self.db.query(JobPosting)
            .filter(JobPosting.id == job_id, JobPosting.deleted_at.is_(None))
            .options(selectinload(JobPosting.department), selectinload(JobPosting.creator))
            .first()
        )
        if not job:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Job posting not found: {job_id}",
            )
        return self.job_to_dto(job)

    def apply_for_job(
        self,
        job_id: int,
        request: ApplyJobRequest,
        candidate_user: Optional[User] = None,
    ) -> JobApplicationDto:
        job = (
            self.db.query(JobPosting)
            .filter(JobPosting.id == job_id, JobPosting.deleted_at.is_(None))
            .options(selectinload(JobPosting.department))
            .first()
        )
        if not job:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Job posting not found: {job_id}",
            )

        if job.status.upper() != "PUBLISHED":
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="This job posting is not accepting applications at this time",
            )

        email = request.email.strip().lower()

        # Find or create candidate profile
        candidate = (
            self.db.query(CandidateProfile)
            .filter(CandidateProfile.email == email)
            .first()
        )
        if not candidate:
            candidate = CandidateProfile(
                user_id=candidate_user.id if candidate_user else None,
                first_name=request.firstName.strip(),
                last_name=request.lastName.strip(),
                email=email,
                phone=request.phone,
                current_company=request.currentCompany,
                current_title=request.currentTitle,
                experience_years=request.experienceYears,
                resume_url=request.resumeUrl,
                resume_filename=request.resumeFilename or "resume.pdf",
                skills_summary=request.skillsSummary,
                linkedin_url=request.linkedinUrl,
                source="CAREER_PORTAL",
            )
            self.db.add(candidate)
            self.db.flush()
        else:
            if candidate_user and not candidate.user_id:
                candidate.user_id = candidate_user.id
            if request.resumeUrl:
                candidate.resume_url = request.resumeUrl
                candidate.resume_filename = request.resumeFilename or "resume.pdf"

        # Check duplicate application
        existing_app = (
            self.db.query(JobApplication)
            .filter(
                JobApplication.job_id == job.id,
                JobApplication.candidate_id == candidate.id,
                JobApplication.deleted_at.is_(None),
            )
            .first()
        )
        if existing_app:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="You have already submitted an application for this job opening",
            )

        application = JobApplication(
            job_id=job.id,
            candidate_id=candidate.id,
            status="APPLIED",
            cover_letter=request.coverLetter,
            resume_url=request.resumeUrl,
        )
        self.db.add(application)
        self.db.commit()
        self.db.refresh(application)

        actor_id = candidate_user.id if candidate_user else None
        actor_name = candidate_user.username if candidate_user else candidate.email

        AuditService.log(
            self.db,
            actor_id=actor_id,
            actor_username=actor_name,
            actor_role="CANDIDATE",
            action="JOB_APPLIED",
            entity_type="APPLICATION",
            entity_id=application.id,
            details={"jobId": job.id, "candidateEmail": candidate.email},
        )
        self.db.commit()

        return self.application_to_dto(application)

    def get_applications_for_job(
        self, job_id: int, page: int = 0, size: int = 10
    ) -> PageResponse[JobApplicationDto]:
        stmt = (
            select(JobApplication)
            .where(JobApplication.job_id == job_id, JobApplication.deleted_at.is_(None))
            .options(
                selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(JobApplication.candidate),
            )
            .order_by(JobApplication.applied_at.desc())
        )

        count_stmt = select(func.count(JobApplication.id)).where(
            JobApplication.job_id == job_id, JobApplication.deleted_at.is_(None)
        )
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        applications = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.application_to_dto(a) for a in applications],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def update_application_status(
        self,
        application_id: int,
        status_name: str,
        rejection_reason: Optional[str],
        actor: User,
    ) -> JobApplicationDto:
        app = (
            self.db.query(JobApplication)
            .filter(JobApplication.id == application_id, JobApplication.deleted_at.is_(None))
            .options(
                selectinload(JobApplication.job).selectinload(JobPosting.department),
                selectinload(JobApplication.candidate),
            )
            .first()
        )
        if not app:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Application not found: {application_id}",
            )

        old_status = app.status
        clean_status = status_name.strip().upper()
        app.status = clean_status
        if clean_status == "REJECTED" and rejection_reason:
            app.rejection_reason = rejection_reason

        self.db.commit()
        self.db.refresh(app)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="APPLICATION_STAGE_CHANGED",
            entity_type="APPLICATION",
            entity_id=app.id,
            details={"oldStatus": old_status, "newStatus": clean_status},
        )
        self.db.commit()

        return self.application_to_dto(app)
