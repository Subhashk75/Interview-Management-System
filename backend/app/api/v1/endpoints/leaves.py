from datetime import date
from typing import List, Optional
from fastapi import APIRouter, Depends, Query, status
from sqlalchemy.orm import Session

from app.core.dependencies import get_current_user
from app.core.permissions import require_hr_or_admin, require_manager_or_above
from app.database.session import get_db
from app.models.user import User
from app.schemas.common import ApiResponse, PageResponse
from app.schemas.leave import (
    HolidayDto,
    HolidayRequest,
    LeaveApplicationDto,
    LeaveApplicationRequest,
    LeaveApprovalRequest,
)
from app.services.leave_service import LeaveService

router = APIRouter(prefix="/leaves", tags=["Leave & Holiday Management"])


@router.post(
    "/holidays",
    response_model=ApiResponse[HolidayDto],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_hr_or_admin)],
)
def create_holiday(
    request: HolidayRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    holiday = service.create_holiday(request, current_user)
    return ApiResponse(
        success=True,
        message="Holiday created successfully",
        data=holiday,
    )


@router.get(
    "/holidays",
    response_model=ApiResponse[List[HolidayDto]],
)
def get_holidays(
    startDate: Optional[date] = Query(None),
    endDate: Optional[date] = Query(None),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    holidays = service.get_holidays(startDate, endDate)
    return ApiResponse(
        success=True,
        message="Holidays retrieved successfully",
        data=holidays,
    )


@router.delete(
    "/holidays/{holiday_id}",
    response_model=ApiResponse[None],
    dependencies=[Depends(require_hr_or_admin)],
)
def delete_holiday(
    holiday_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    service.delete_holiday(holiday_id, current_user)
    return ApiResponse(
        success=True,
        message="Holiday deleted successfully",
        data=None,
    )


@router.post(
    "/applications",
    response_model=ApiResponse[LeaveApplicationDto],
    status_code=status.HTTP_201_CREATED,
)
def apply_for_leave(
    request: LeaveApplicationRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    application = service.apply_for_leave(request, current_user)
    return ApiResponse(
        success=True,
        message="Leave application submitted successfully",
        data=application,
    )


@router.get(
    "/applications/my",
    response_model=ApiResponse[PageResponse[LeaveApplicationDto]],
)
def get_my_leaves(
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    leaves = service.get_my_leaves(current_user, page=page, size=size)
    return ApiResponse(
        success=True,
        message="Personal leaves retrieved successfully",
        data=leaves,
    )


@router.get(
    "/applications",
    response_model=ApiResponse[PageResponse[LeaveApplicationDto]],
    dependencies=[Depends(require_manager_or_above)],
)
def get_all_leaves(
    status: Optional[str] = Query(None),
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    leaves = service.getAllLeaves(status, page=page, size=size)
    return ApiResponse(
        success=True,
        message="Leave applications retrieved successfully",
        data=leaves,
    )


@router.post(
    "/applications/{leave_id}/decision",
    response_model=ApiResponse[LeaveApplicationDto],
    dependencies=[Depends(require_manager_or_above)],
)
def evaluate_leave(
    leave_id: int,
    request: LeaveApprovalRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = LeaveService(db)
    evaluated = service.evaluate_leave(leave_id, request, current_user)
    return ApiResponse(
        success=True,
        message="Leave decision recorded successfully",
        data=evaluated,
    )
