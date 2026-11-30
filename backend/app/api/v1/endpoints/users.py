from typing import Optional
from fastapi import APIRouter, Depends, HTTPException, Query, status
from sqlalchemy.orm import Session

from app.core.dependencies import get_current_user, require_roles
from app.core.permissions import require_admin, require_hr_or_admin
from app.database.session import get_db
from app.models.user import User
from app.schemas.common import ApiResponse, PageResponse
from app.schemas.user import (
    CreateUserRequest,
    CreatedUserResponse,
    UpdateUserRequest,
    UpdateUserStatusRequest,
    UserDto,
    UserMetricsResponse,
)
from app.services.user_service import UserService

router = APIRouter(prefix="/users", tags=["User Management"])


@router.post(
    "",
    response_model=ApiResponse[CreatedUserResponse],
    status_code=status.HTTP_201_CREATED,
    dependencies=[Depends(require_admin)],
)
def create_user(
    request: CreateUserRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    result = service.create_user(request, current_user)
    return ApiResponse(
        success=True,
        message="User created successfully. Temporary credentials were sent to the user's email.",
        data=result,
    )


@router.get(
    "/metrics",
    response_model=ApiResponse[UserMetricsResponse],
    dependencies=[Depends(require_admin)],
)
def get_user_metrics(
    db: Session = Depends(get_db),
):
    service = UserService(db)
    metrics = service.get_user_metrics()
    return ApiResponse(
        success=True,
        message="User metrics retrieved successfully",
        data=metrics,
    )


@router.get(
    "",
    response_model=ApiResponse[PageResponse[UserDto]],
    dependencies=[Depends(require_hr_or_admin)],
)
def list_users(
    search: Optional[str] = Query(None),
    role: Optional[str] = Query(None),
    status: Optional[str] = Query(None),
    departmentId: Optional[int] = Query(None),
    page: int = Query(0, ge=0),
    size: int = Query(10, ge=1, le=100),
    sortBy: str = Query("createdAt"),
    direction: str = Query("desc"),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    users = service.get_users(
        search=search,
        role=role,
        department_id=departmentId,
        status=status,
        page=page,
        size=size,
        sort_by=sortBy,
        direction=direction,
    )
    return ApiResponse(
        success=True,
        message="Users retrieved successfully",
        data=users,
    )


@router.get(
    "/{user_id}",
    response_model=ApiResponse[UserDto],
)
def get_user_by_id(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    # Allow Admin, HR, or self
    role_name = current_user.role.name.upper() if current_user.role else ""
    if role_name not in {"ADMIN", "HR"} and current_user.id != user_id:
        raise HTTPException(
            status_code=status.HTTP_403_FORBIDDEN,
            detail="You do not have permission to view this profile",
        )

    service = UserService(db)
    user_dto = service.get_user_by_id(user_id)
    return ApiResponse(
        success=True,
        message="User profile retrieved successfully",
        data=user_dto,
    )


@router.put(
    "/{user_id}",
    response_model=ApiResponse[UserDto],
    dependencies=[Depends(require_admin)],
)
def update_user(
    user_id: int,
    request: UpdateUserRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    updated = service.update_user(user_id, request, current_user)
    return ApiResponse(
        success=True,
        message="User profile updated successfully",
        data=updated,
    )


@router.patch(
    "/{user_id}/status",
    response_model=ApiResponse[UserDto],
    dependencies=[Depends(require_admin)],
)
def update_user_status(
    user_id: int,
    request: UpdateUserStatusRequest,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    updated = service.update_user_status(user_id, request.status, current_user)
    return ApiResponse(
        success=True,
        message=f"User status updated to {request.status}",
        data=updated,
    )


@router.post(
    "/{user_id}/approve",
    response_model=ApiResponse[UserDto],
    dependencies=[Depends(require_admin)],
)
def approve_user(
    user_id: int,
    approve: bool = Query(...),
    notes: Optional[str] = Query(None),
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    user_dto = service.approve_user_account(user_id, approve, notes, current_user)
    msg = "Account approved" if approve else "Account rejected"
    return ApiResponse(
        success=True,
        message=msg,
        data=user_dto,
    )


@router.delete(
    "/{user_id}",
    response_model=ApiResponse[None],
    dependencies=[Depends(require_admin)],
)
def delete_user(
    user_id: int,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = UserService(db)
    service.delete_user(user_id, current_user)
    return ApiResponse(
        success=True,
        message="User soft-deleted successfully",
        data=None,
    )
