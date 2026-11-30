from typing import Optional
from fastapi import APIRouter, Cookie, Depends, HTTPException, Request, Response, status
from sqlalchemy.orm import Session

from app.core.config import settings
from app.core.dependencies import get_client_ip, get_current_user
from app.database.session import get_db
from app.models.user import User
from app.schemas.auth import (
    CandidateRegisterRequest,
    ChangePasswordRequest,
    ForgotPasswordRequest,
    LoginRequest,
    LoginResponse,
    ResetPasswordRequest,
)
from app.schemas.common import ApiResponse
from app.schemas.user import UserDto
from app.services.auth_service import AuthService

router = APIRouter(prefix="/auth", tags=["Authentication & Account Security"])


def set_refresh_cookie(response: Response, refresh_token: str, remember_me: bool) -> None:
    max_age = (
        settings.REFRESH_TOKEN_EXPIRE_DAYS * 86400 if remember_me else None
    )
    response.set_cookie(
        key=settings.REFRESH_COOKIE_NAME,
        value=refresh_token,
        httponly=True,
        secure=settings.COOKIE_SECURE,
        samesite=settings.COOKIE_SAMESITE,
        path=settings.COOKIE_PATH,
        max_age=max_age,
    )


def clear_refresh_cookie(response: Response) -> None:
    response.delete_cookie(
        key=settings.REFRESH_COOKIE_NAME,
        path=settings.COOKIE_PATH,
        httponly=True,
        secure=settings.COOKIE_SECURE,
        samesite=settings.COOKIE_SAMESITE,
    )


@router.post("/login", response_model=ApiResponse[LoginResponse])
def login(
    request: LoginRequest,
    req: Request,
    response: Response,
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    client_ip = get_client_ip(req)
    user_agent = req.headers.get("User-Agent")

    login_data, refresh_token = service.login(
        request, ip_address=client_ip, user_agent=user_agent
    )
    set_refresh_cookie(response, refresh_token, request.rememberMe)

    return ApiResponse(
        success=True,
        message="Login successful",
        data=login_data,
    )


@router.post(
    "/signup",
    response_model=ApiResponse[UserDto],
    status_code=status.HTTP_201_CREATED,
)
@router.post(
    "/register-candidate",
    response_model=ApiResponse[UserDto],
    status_code=status.HTTP_201_CREATED,
)
def signup(
    request: CandidateRegisterRequest,
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    created_user = service.register_candidate(request)
    return ApiResponse(
        success=True,
        message="Candidate account registered successfully",
        data=created_user,
    )


@router.post("/forgot-password", response_model=ApiResponse[None])
def forgot_password(
    request: ForgotPasswordRequest,
    req: Request,
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    client_ip = get_client_ip(req)
    service.forgot_password(request.email, client_ip)
    return ApiResponse(
        success=True,
        message="If an account exists for that email, password reset instructions will be sent.",
        data=None,
    )


@router.post("/reset-password", response_model=ApiResponse[None])
def reset_password(
    request: ResetPasswordRequest,
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    service.reset_password(request)
    return ApiResponse(
        success=True,
        message="Password reset successfully. Please sign in.",
        data=None,
    )


@router.post("/refresh", response_model=ApiResponse[LoginResponse])
def refresh_token(
    req: Request,
    response: Response,
    ims_refresh_token: Optional[str] = Cookie(None),
    db: Session = Depends(get_db),
):
    if not ims_refresh_token:
        raise HTTPException(
            status_code=status.HTTP_401_UNAUTHORIZED,
            detail="Refresh token is missing",
        )

    service = AuthService(db)
    client_ip = get_client_ip(req)
    user_agent = req.headers.get("User-Agent")

    login_data, new_refresh_token = service.refresh_token(
        ims_refresh_token, ip_address=client_ip, user_agent=user_agent
    )
    set_refresh_cookie(response, new_refresh_token, login_data.rememberMe)

    return ApiResponse(
        success=True,
        message="Token refreshed successfully",
        data=login_data,
    )


@router.post("/change-password", response_model=ApiResponse[LoginResponse])
def change_password(
    request: ChangePasswordRequest,
    req: Request,
    response: Response,
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    client_ip = get_client_ip(req)
    login_data, new_refresh_token = service.change_password(
        current_user.id, request, ip_address=client_ip
    )
    set_refresh_cookie(response, new_refresh_token, False)

    return ApiResponse(
        success=True,
        message="Password changed successfully",
        data=login_data,
    )


@router.get("/me", response_model=ApiResponse[UserDto])
def get_current_user_profile(
    current_user: User = Depends(get_current_user),
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    profile = service.get_current_user_profile(current_user.id)
    return ApiResponse(
        success=True,
        message="User profile retrieved successfully",
        data=profile,
    )


@router.post("/logout", response_model=ApiResponse[None])
def logout(
    response: Response,
    ims_refresh_token: Optional[str] = Cookie(None),
    db: Session = Depends(get_db),
):
    service = AuthService(db)
    service.logout(ims_refresh_token)
    clear_refresh_cookie(response)
    return ApiResponse(
        success=True,
        message="Logged out successfully",
        data=None,
    )
