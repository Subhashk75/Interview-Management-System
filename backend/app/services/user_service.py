from datetime import datetime, timezone
import math
from typing import Optional
from fastapi import HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session, selectinload

from app.core.security import generate_temporary_password, get_password_hash
from app.models.user import Department, Role, User, UserApproval
from app.repositories.user_repository import UserRepository
from app.schemas.common import PageResponse
from app.schemas.user import (
    CreateUserRequest,
    CreatedUserResponse,
    UpdateUserRequest,
    UserDto,
    UserMetricsResponse,
)
from app.services.audit_service import AuditService
from app.services.email_service import EmailService


PROVISIONABLE_ROLES = {"HR", "INTERVIEWER", "MANAGER"}


class UserService:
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

    def create_user(self, request: CreateUserRequest, actor: User) -> CreatedUserResponse:
        clean_role = request.role.replace("ROLE_", "").strip().upper()
        if clean_role not in PROVISIONABLE_ROLES:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Only HR, interviewer, and manager accounts can be provisioned here",
            )

        email = request.email.strip().lower()
        username = request.username.strip().lower()

        if self.user_repo.exists_by_email(email):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"An account is already registered with email: {email}",
            )
        if self.user_repo.exists_by_username(username):
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"An account is already registered with username: {username}",
            )

        role = self.user_repo.get_role_by_name(clean_role)
        if not role:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Role not found: {clean_role}",
            )

        department = None
        if request.departmentId:
            department = self.user_repo.get_department_by_id(request.departmentId)
            if not department:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail=f"Department not found with id: {request.departmentId}",
                )

        temp_password = generate_temporary_password(16)
        password_hash = get_password_hash(temp_password)

        new_user = User(
            username=username,
            full_name=request.fullName.strip(),
            email=email,
            password_hash=password_hash,
            role_id=role.id,
            department_id=department.id if department else None,
            designation=request.designation,
            employment_type=request.employmentType or "FULL_TIME",
            phone=request.phone,
            joining_date=request.joiningDate,
            status="ACTIVE",
            must_change_password=True,
        )
        saved_user = self.user_repo.save(new_user)

        # Send temporary credentials email
        EmailService.send_temporary_credentials_email(
            saved_user.email, saved_user.full_name, temp_password
        )

        # Record approval trail
        approval = UserApproval(
            user_id=saved_user.id,
            approver_id=actor.id,
            status="APPROVED",
            decision_notes="Directly provisioned by Administrator",
            decided_at=datetime.now(timezone.utc),
        )
        self.user_repo.save_approval(approval)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "ADMIN",
            action="USER_CREATED",
            entity_type="USER",
            entity_id=saved_user.id,
            details={"email": saved_user.email, "role": role.name},
        )
        self.db.commit()
        self.db.refresh(saved_user)

        return CreatedUserResponse(user=self.user_to_dto(saved_user))

    def get_users(
        self,
        search: Optional[str] = None,
        role: Optional[str] = None,
        department_id: Optional[int] = None,
        status: Optional[str] = None,
        page: int = 0,
        size: int = 10,
        sort_by: str = "createdAt",
        direction: str = "desc",
    ) -> PageResponse[UserDto]:
        stmt = (
            select(User)
            .where(User.deleted_at.is_(None))
            .options(selectinload(User.role), selectinload(User.department))
        )

        if search:
            term = f"%{search.strip().lower()}%"
            stmt = stmt.where(
                or_(
                    func.lower(User.full_name).like(term),
                    func.lower(User.email).like(term),
                    func.lower(User.username).like(term),
                )
            )

        if role:
            clean_role = role.replace("ROLE_", "").strip().upper()
            stmt = stmt.join(User.role).where(func.upper(Role.name) == clean_role)

        if department_id:
            stmt = stmt.where(User.department_id == department_id)

        if status:
            stmt = stmt.where(func.upper(User.status) == status.strip().upper())

        # Count total
        count_stmt = select(func.count()).select_from(stmt.subquery())
        total_elements = self.db.scalar(count_stmt) or 0

        # Sorting
        sort_column = User.created_at
        if sort_by == "fullName":
            sort_column = User.full_name
        elif sort_by == "email":
            sort_column = User.email
        elif sort_by == "username":
            sort_column = User.username

        if direction.lower() == "asc":
            stmt = stmt.order_by(sort_column.asc())
        else:
            stmt = stmt.order_by(sort_column.desc())

        # Pagination
        stmt = stmt.offset(page * size).limit(size)
        users = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        is_last = (page + 1) >= total_pages

        content = [self.user_to_dto(u) for u in users]
        return PageResponse(
            content=content,
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=is_last,
        )

    def get_user_by_id(self, user_id: int) -> UserDto:
        user = self.user_repo.get_by_id(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )
        return self.user_to_dto(user)

    def update_user(self, user_id: int, request: UpdateUserRequest, actor: User) -> UserDto:
        user = self.user_repo.get_by_id_for_update(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )

        user.full_name = request.fullName.strip()
        if request.departmentId is not None:
            department = self.user_repo.get_department_by_id(request.departmentId)
            if not department:
                raise HTTPException(
                    status_code=status.HTTP_404_NOT_FOUND,
                    detail=f"Department not found with id: {request.departmentId}",
                )
            user.department_id = department.id

        if request.designation is not None:
            user.designation = request.designation
        if request.employmentType is not None:
            user.employment_type = request.employmentType
        if request.phone is not None:
            user.phone = request.phone
        if request.joiningDate is not None:
            user.joining_date = request.joiningDate

        self.db.commit()
        self.db.refresh(user)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "ADMIN",
            action="USER_UPDATED",
            entity_type="USER",
            entity_id=user.id,
            details={"fullName": user.full_name},
        )
        self.db.commit()

        return self.user_to_dto(user)

    def update_user_status(self, user_id: int, new_status: str, actor: User) -> UserDto:
        user = self.user_repo.get_by_id_for_update(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )

        previous_status = user.status
        clean_status = new_status.strip().upper()
        user.status = clean_status

        if clean_status != "ACTIVE":
            self.user_repo.revoke_all_sessions_for_user(user_id)

        self.db.commit()
        self.db.refresh(user)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "ADMIN",
            action="USER_STATUS_CHANGED",
            entity_type="USER",
            entity_id=user.id,
            details={"previousStatus": previous_status, "newStatus": clean_status},
        )
        self.db.commit()

        return self.user_to_dto(user)

    def approve_user_account(
        self, user_id: int, approve: bool, notes: Optional[str], actor: User
    ) -> UserDto:
        user = self.user_repo.get_by_id_for_update(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )

        approval = self.user_repo.get_approval_by_user_id(user_id)
        if not approval:
            approval = UserApproval(user_id=user.id)
            self.db.add(approval)

        approval.approver_id = actor.id
        approval.decided_at = datetime.now(timezone.utc)
        approval.decision_notes = notes

        if approve:
            approval.status = "APPROVED"
            user.status = "ACTIVE"
        else:
            approval.status = "REJECTED"
            approval.rejection_reason = notes
            user.status = "INACTIVE"
            self.user_repo.revoke_all_sessions_for_user(user_id)

        self.db.commit()
        self.db.refresh(user)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "ADMIN",
            action="USER_ACCOUNT_APPROVED" if approve else "USER_ACCOUNT_REJECTED",
            entity_type="USER",
            entity_id=user.id,
            details={"decisionNotes": notes or ""},
        )
        self.db.commit()

        return self.user_to_dto(user)

    def delete_user(self, user_id: int, actor: User) -> None:
        user = self.user_repo.get_by_id_for_update(user_id)
        if not user:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"User not found with id: {user_id}",
            )

        user.deleted_at = datetime.now(timezone.utc)
        user.status = "INACTIVE"
        self.user_repo.revoke_all_sessions_for_user(user_id)
        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "ADMIN",
            action="USER_DELETED",
            entity_type="USER",
            entity_id=user.id,
            details={"email": user.email},
        )
        self.db.commit()

    def get_user_metrics(self) -> UserMetricsResponse:
        base_query = select(User).where(User.deleted_at.is_(None))
        total_users = self.db.scalar(select(func.count(User.id)).where(User.deleted_at.is_(None))) or 0
        active_users = self.db.scalar(
            select(func.count(User.id)).where(User.deleted_at.is_(None), User.status == "ACTIVE")
        ) or 0

        def count_role(role_name: str) -> int:
            return (
                self.db.scalar(
                    select(func.count(User.id))
                    .join(User.role)
                    .where(User.deleted_at.is_(None), func.upper(Role.name) == role_name.upper())
                )
                or 0
            )

        return UserMetricsResponse(
            totalUsers=total_users,
            activeUsers=active_users,
            hrCount=count_role("HR"),
            interviewerCount=count_role("INTERVIEWER"),
            managerCount=count_role("MANAGER"),
            candidateCount=count_role("CANDIDATE"),
        )
