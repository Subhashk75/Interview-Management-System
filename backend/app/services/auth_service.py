from datetime import datetime, timedelta, timezone
from typing import Optional, Tuple
from fastapi import HTTPException, status
from sqlalchemy.orm import Session
import uuid

from app.core.config import settings
from app.core.jwt import (
    decode_token,
    extract_session_id,
    extract_user_id,
    generate_access_token,
    generate_refresh_token,
    is_refresh_token,
)
from app.core.security import (
    generate_secure_token,
    get_password_hash,
    hash_token_sha256,
    verify_password,
)
from app.models.auth import PasswordResetToken
from app.models.job import CandidateProfile
from app.models.user import Role, User
from app.repositories.user_repository import UserRepository
from app.schemas.auth import (
    CandidateRegisterRequest,
    ChangePasswordRequest,
    LoginRequest,
    LoginResponse,
    ResetPasswordRequest,
)
from app.schemas.user import UserDto
from app.services.email_service import EmailService
from app.services.audit_service import AuditService


class AuthService:
    def __init__(self, db: Session):
        self.db = db
        self.user_repo = UserRepository(db)

    def user_to_dto(self, user: User) -> UserDto:
        role_name = user.role.name if user.role else "CANDIDATE"
        dept_id = user.department.id if user.department else None
        dept_name = user.department.name if user.department else None

        return UserDto(
            id=user.id,
            username=user.username,
            fullName=user.full_name,
            email=user.email,
            role=role_name,
            departmentId=dept_id,
            departmentName=dept_name,
            designation=user.designation,
            employmentType=user.employment_type or "FULL_TIME",
            phone=user.phone,
            status=user.status,
            mustChangePassword=user.must_change_password,
            requiresPasswordChange=user.must_change_password,
            joiningDate=user.joining_date,
            createdAt=user.created_at,
        )

    def login(
        self,
        request: LoginRequest,
        ip_address: Optional[str] = None,
        user_agent: Optional[str] = None,
    ) -> Tuple[LoginResponse, str]:
        identifier = request.email.strip().lower()
        user = self.user_repo.get_by_email_or_username(identifier)

        if not user or not verify_password(request.password, user.password_hash):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid credentials",
            )

        if not user.is_active or self._is_approval_pending(user):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid credentials",
            )

        role_name = user.role.name if user.role else "CANDIDATE"
        session_id = str(uuid.uuid4())

        access_token = generate_access_token(
            user_id=user.id,
            email=user.email,
            username=user.username,
            role=role_name,
            must_change_password=user.must_change_password,
        )

        refresh_expires = datetime.now(timezone.utc) + timedelta(
            days=settings.REFRESH_TOKEN_EXPIRE_DAYS
        )
        refresh_token = generate_refresh_token(
            user_id=user.id,
            session_id=session_id,
        )

        self.user_repo.create_session(
            user_id=user.id,
            refresh_token_hash=hash_token_sha256(refresh_token),
            expires_at=refresh_expires,
            remember_me=request.rememberMe,
            ip_address=ip_address,
            user_agent=user_agent,
        )
        self.db.commit()

        user_dto = self.user_to_dto(user)
        login_response = LoginResponse(
            accessToken=access_token,
            refreshToken=refresh_token,
            tokenType="Bearer",
            expiresIn=settings.ACCESS_TOKEN_EXPIRE_MINUTES * 60,
            rememberMe=request.rememberMe,
            user=user_dto,
        )

        AuditService.log(
            self.db,
            actor_id=user.id,
            actor_username=user.username,
            actor_role=role_name,
            action="USER_LOGIN",
            entity_type="USER",
            entity_id=user.id,
            ip_address=ip_address,
        )
        self.db.commit()

        return login_response, refresh_token

    def register_candidate(self, request: CandidateRegisterRequest) -> UserDto:
        if request.password != request.confirmPassword:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Password and confirm password do not match",
            )

        email = request.email.strip().lower()
        username = request.username.strip().lower()

        if self.user_repo.exists_by_email(email):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"An account is already registered with this email: {email}",
            )
        if self.user_repo.exists_by_username(username):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"An account is already registered with this username: {username}",
            )

        candidate_role = self.user_repo.get_role_by_name("CANDIDATE")
        if not candidate_role:
            raise HTTPException(
                status_code=status.HTTP_500_INTERNAL_SERVER_ERROR,
                detail="Candidate role not found in system",
            )

        user = User(
            username=username,
            full_name=request.fullName.strip(),
            email=email,
            password_hash=get_password_hash(request.password),
            role_id=candidate_role.id,
            phone=request.phone,
            status="ACTIVE",
            must_change_password=False,
            employment_type="CANDIDATE",
        )
        user = self.user_repo.save(user)

        # Create or link CandidateProfile
        profile = (
            self.db.query(CandidateProfile)
            .filter(CandidateProfile.email == email)
            .first()
        )
        if profile:
            if profile.user_id is not None:
                raise HTTPException(
                    status_code=status.HTTP_400_BAD_REQUEST,
                    detail="A candidate account is already linked to this profile",
                )
            profile.user_id = user.id
            if not profile.phone and request.phone:
                profile.phone = request.phone
        else:
            names = request.fullName.strip().split(" ", 1)
            first_name = names[0]
            last_name = names[1] if len(names) > 1 else ""
            profile = CandidateProfile(
                user_id=user.id,
                first_name=first_name,
                last_name=last_name,
                email=email,
                phone=request.phone,
                source="CAREER_PORTAL",
            )
            self.db.add(profile)

        self.db.commit()
        self.db.refresh(user)

        AuditService.log(
            self.db,
            actor_id=user.id,
            actor_username=user.username,
            actor_role="CANDIDATE",
            action="CANDIDATE_REGISTERED",
            entity_type="USER",
            entity_id=user.id,
        )
        self.db.commit()

        return self.user_to_dto(user)

    def forgot_password(self, email: str, remote_ip: str) -> None:
        clean_email = email.strip().lower()
        key = hash_token_sha256(f"pw_reset_{clean_email}_{remote_ip}")

        allowed = self.user_repo.check_and_update_rate_limit(
            request_key=key,
            max_limit=settings.PASSWORD_RESET_EMAIL_LIMIT,
            window_minutes=settings.PASSWORD_RESET_RATE_LIMIT_WINDOW_MINUTES,
        )
        if not allowed:
            return

        user = self.user_repo.get_by_email_for_update(clean_email)
        if not user or not user.is_active:
            return

        raw_token = generate_secure_token(32)
        token_hash = hash_token_sha256(raw_token)
        now = datetime.now(timezone.utc)
        expires_at = now + timedelta(minutes=settings.PASSWORD_RESET_TOKEN_EXPIRE_MINUTES)

        self.user_repo.invalidate_active_reset_tokens(user.id)
        self.user_repo.save_reset_token(
            PasswordResetToken(
                user_id=user.id,
                token_hash=token_hash,
                expires_at=expires_at,
            )
        )
        self.db.commit()

        EmailService.send_password_reset_email(user.email, raw_token)

    def reset_password(self, request: ResetPasswordRequest) -> None:
        if request.newPassword != request.confirmPassword:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="New password and confirm password do not match",
            )

        token_hash = hash_token_sha256(request.token)
        reset_token = self.user_repo.get_reset_token_for_update(token_hash)
        if not reset_token:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Reset link is invalid or has expired.",
            )

        now = datetime.now(timezone.utc)
        token_expiry = (
            reset_token.expires_at.replace(tzinfo=timezone.utc)
            if reset_token.expires_at.tzinfo is None
            else reset_token.expires_at
        )

        if reset_token.used_at is not None:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Reset link has already been used. Request a new link.",
            )
        if token_expiry < now:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Reset link has expired. Request a new link.",
            )

        user = self.user_repo.get_by_id_for_update(reset_token.user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Reset link is invalid or has expired.",
            )

        user.password_hash = get_password_hash(request.newPassword)
        user.must_change_password = False
        reset_token.used_at = now
        self.user_repo.invalidate_active_reset_tokens(user.id)
        self.user_repo.revoke_all_sessions_for_user(user.id)
        self.db.commit()

    def refresh_token(
        self,
        token: str,
        ip_address: Optional[str] = None,
        user_agent: Optional[str] = None,
    ) -> Tuple[LoginResponse, str]:
        if not is_refresh_token(token):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or expired refresh token",
            )

        user_id = extract_user_id(token)
        if not user_id:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or expired refresh token",
            )

        user = self.user_repo.get_by_id(user_id)
        if not user or not user.is_active or self._is_approval_pending(user):
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or expired refresh token",
            )

        token_hash = hash_token_sha256(token)
        session = self.user_repo.get_active_session_by_hash(token_hash)
        if not session:
            raise HTTPException(
                status_code=status.HTTP_401_UNAUTHORIZED,
                detail="Invalid or expired refresh token",
            )

        # Rotate refresh token
        self.user_repo.revoke_session_by_hash(token_hash)
        new_session_id = str(uuid.uuid4())
        role_name = user.role.name if user.role else "CANDIDATE"

        new_access_token = generate_access_token(
            user_id=user.id,
            email=user.email,
            username=user.username,
            role=role_name,
            must_change_password=user.must_change_password,
        )

        new_refresh_token = generate_refresh_token(
            user_id=user.id,
            session_id=new_session_id,
        )
        refresh_expires = datetime.now(timezone.utc) + timedelta(
            days=settings.REFRESH_TOKEN_EXPIRE_DAYS
        )

        self.user_repo.create_session(
            user_id=user.id,
            refresh_token_hash=hash_token_sha256(new_refresh_token),
            expires_at=refresh_expires,
            remember_me=session.remember_me,
            ip_address=ip_address,
            user_agent=user_agent,
        )
        self.db.commit()

        login_response = LoginResponse(
            accessToken=new_access_token,
            refreshToken=new_refresh_token,
            tokenType="Bearer",
            expiresIn=settings.ACCESS_TOKEN_EXPIRE_MINUTES * 60,
            rememberMe=session.remember_me,
            user=self.user_to_dto(user),
        )

        return login_response, new_refresh_token

    def change_password(
        self,
        user_id: int,
        request: ChangePasswordRequest,
        ip_address: Optional[str] = None,
    ) -> Tuple[LoginResponse, str]:
        user = self.user_repo.get_by_id_for_update(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )

        if not verify_password(request.currentPassword, user.password_hash):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Current password does not match records",
            )
        if request.newPassword != request.confirmPassword:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="New password and confirm password do not match",
            )
        if verify_password(request.newPassword, user.password_hash):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="New password cannot be identical to current password",
            )

        user.password_hash = get_password_hash(request.newPassword)
        user.must_change_password = False
        self.user_repo.revoke_all_sessions_for_user(user.id)

        role_name = user.role.name if user.role else "CANDIDATE"
        session_id = str(uuid.uuid4())
        new_access_token = generate_access_token(
            user_id=user.id,
            email=user.email,
            username=user.username,
            role=role_name,
            must_change_password=False,
        )
        new_refresh_token = generate_refresh_token(
            user_id=user.id,
            session_id=session_id,
        )
        refresh_expires = datetime.now(timezone.utc) + timedelta(
            days=settings.REFRESH_TOKEN_EXPIRE_DAYS
        )

        self.user_repo.create_session(
            user_id=user.id,
            refresh_token_hash=hash_token_sha256(new_refresh_token),
            expires_at=refresh_expires,
            remember_me=False,
            ip_address=ip_address,
        )
        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=user.id,
            actor_username=user.username,
            actor_role=role_name,
            action="PASSWORD_CHANGED",
            entity_type="USER",
            entity_id=user.id,
            ip_address=ip_address,
        )
        self.db.commit()

        login_response = LoginResponse(
            accessToken=new_access_token,
            refreshToken=new_refresh_token,
            tokenType="Bearer",
            expiresIn=settings.ACCESS_TOKEN_EXPIRE_MINUTES * 60,
            rememberMe=False,
            user=self.user_to_dto(user),
        )

        return login_response, new_refresh_token

    def logout(self, refresh_token: Optional[str]) -> None:
        if refresh_token:
            token_hash = hash_token_sha256(refresh_token)
            self.user_repo.revoke_session_by_hash(token_hash)
            self.db.commit()

    def get_current_user_profile(self, user_id: int) -> UserDto:
        user = self.user_repo.get_by_id(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )
        return self.user_to_dto(user)

    def _is_approval_pending(self, user: User) -> bool:
        approval = self.user_repo.get_approval_by_user_id(user.id)
        if approval:
            return approval.status.upper() != "APPROVED"
        return False
