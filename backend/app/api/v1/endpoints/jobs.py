from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy.orm import Session

from app.core.dependencies import get_current_user, require_roles, security
from app.core.permissions import require_hr_or_admin, require_manager_or_above
from app.database.session import get_db
from app.models.user import User
from app.schemas.common import ApiResponse, PageResponse
from app.schemas.job import (
    ApplyJobRequest,
    CreateJobRequest,
    JobApplicationDto,
    JobPostingDto,
    UpdateJobRequest,
)
from app.services.job_service import JobService

router = APIRouter(prefix="/jobs", tags=["Recruitment & Job Management"])


@router.post(
    "",
    response_model=ApiResponse[JobPostingDto],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_hr_or_admin)],
)
def create_job(
    request: CreateJobRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    job = service.create_job(request, current_user)
    return ApiResponse(
        success=True,
        message="Job posting created successfully",
        data=job,
    )


@router.put(
    "/{job_id}",
    response_model=ApiResponse[JobPostingDto],
    dependencies=[Depends(require_hr_or_admin)],
)
def update_job(
    job_id: int,
    request: UpdateJobRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    job = service.update_job(job_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Job posting updated successfully",
        data=job,
    )


@router.get(
    "/public",
    response_model=ApiResponse[PageResponse[JobPostingDto]],
)
def get_public_jobs(
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    jobs = service.get_public_jobs(page=page, size=size)
    return ApiResponse(
        success=True,
        message="Published jobs retrieved successfully",
        data=jobs,
    )


@router.get(
    "",
    response_model=ApiResponse[PageResponse[JobPostingDto]],
    dependencies=[Depends(require_manager_or_above)],
)
def search_jobs(
    status: Optional[str] = Query(None),
    departmentId: Optional[int] = Query(None),
    search: Optional[str] = Query(None),
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    jobs = service.search_jobs(
        status=status,
        department_id=departmentId,
        search=search,
        page=page,
        size=size,
    )
    return ApiResponse(
        success=True,
        message="Jobs retrieved successfully",
        data=jobs,
    )


@router.get(
    "/{job_id}",
    response_model=ApiResponse[JobPostingDto],
)
def get_job_by_id(
    job_id: int,
    db: Session = Depends(get_db),
):
    service = JobService(db)
    job = service.get_job_by_id(job_id)
    return ApiResponse(
        success=True,
        message="Job retrieved successfully",
        data=job,
    )


@router.post(
    "/{job_id}/apply",
    response_model=ApiResponse[JobApplicationDto],
    status_code=status.HTTP_201_CREATED,
)
def apply_for_job(
    job_id: int,
    request: ApplyJobRequest,
    current_user: Optional[User] = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    application = service.apply_for_job(job_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Job application submitted successfully",
        data=application,
    )


@router.get(
    "/{job_id}/applications",
    response_model=ApiResponse[PageResponse[JobApplicationDto]],
    dependencies=[Depends(require_manager_or_above)],
)
def get_applications(
    job_id: int,
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    applications = service.get_applications_for_job(job_id, page=page, size=size)
    return ApiResponse(
        success=True,
        message="Applications retrieved successfully",
        data=applications,
    )


@router.patch(
    "/applications/{application_id}/status",
    response_model=ApiResponse[JobApplicationDto],
    dependencies=[Depends(require_hr_or_admin)],
)
def update_application_status(
    application_id: int,
    status: str = Query(...),
    rejectionReason: Optional[str] = Query(None),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = JobService(db)
    updated = service.update_application_status(
        application_id, status, rejectionReason, current_user
    )
    return ApiResponse(
        success=True,
        message=f"Application status updated to {status}",
        data=updated,
    )
