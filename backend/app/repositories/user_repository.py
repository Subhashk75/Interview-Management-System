from datetime import datetime, timedelta, timezone
from typing import List, Optional, Tuple
from sqlalchemy import func, or_, select, update
from sqlalchemy.orm import Session, selectinload
from app.models.auth import PasswordResetRateLimit, PasswordResetToken, UserSession
from app.models.user import Department, Role, User, UserApproval
from app.core.config import settings


class UserRepository:
    def __init__(self, db: Session):
        self.db = db

    def get_by_id(self, user_id: int) -> Optional[User]:
        stmt = (
            select(User)
            .where(User.id == user_id, User.deleted_at.is_(None))
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def get_by_id_for_update(self, user_id: int) -> Optional[User]:
        stmt = (
            select(User)
            .where(User.id == user_id, User.deleted_at.is_(None))
            .with_for_update()
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def get_by_email(self, email: str) -> Optional[User]:
        stmt = (
            select(User)
            .where(func.lower(User.email) == email.lower().strip(), User.deleted_at.is_(None))
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def get_by_email_for_update(self, email: str) -> Optional[User]:
        stmt = (
            select(User)
            .where(func.lower(User.email) == email.lower().strip(), User.deleted_at.is_(None))
            .with_for_update()
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def get_by_username(self, username: str) -> Optional[User]:
        stmt = (
            select(User)
            .where(func.lower(User.username) == username.lower().strip(), User.deleted_at.is_(None))
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def get_by_email_or_username(self, identifier: str) -> Optional[User]:
        clean_id = identifier.lower().strip()
        stmt = (
            select(User)
            .where(
                or_(
                    func.lower(User.email) == clean_id,
                    func.lower(User.username) == clean_id,
                ),
                User.deleted_at.is_(None),
            )
            .options(selectinload(User.role), selectinload(User.department))
        )
        return self.db.scalars(stmt).first()

    def exists_by_email(self, email: str) -> bool:
        stmt = select(func.count(User.id)).where(
            func.lower(User.email) == email.lower().strip(),
            User.deleted_at.is_(None),
        )
        return (self.db.scalar(stmt) or 0) > 0

    def exists_by_username(self, username: str) -> bool:
        stmt = select(func.count(User.id)).where(
            func.lower(User.username) == username.lower().strip(),
            User.deleted_at.is_(None),
        )
        return (self.db.scalar(stmt) or 0) > 0

    def save(self, user: User) -> User:
        self.db.add(user)
        self.db.flush()
        return user

    # Roles & Departments
    def get_role_by_name(self, name: str) -> Optional[Role]:
        # Handle "ROLE_ADMIN" or "ADMIN"
        clean_name = name.replace("ROLE_", "").strip().upper()
        stmt = select(Role).where(func.upper(Role.name) == clean_name)
        return self.db.scalars(stmt).first()

    def get_department_by_id(self, dept_id: int) -> Optional[Department]:
        return self.db.get(Department, dept_id)

    def get_department_by_code(self, code: str) -> Optional[Department]:
        stmt = select(Department).where(func.upper(Department.code) == code.upper().strip())
        return self.db.scalars(stmt).first()

    # Approvals
    def get_approval_by_user_id(self, user_id: int) -> Optional[UserApproval]:
        stmt = select(UserApproval).where(UserApproval.user_id == user_id)
        return self.db.scalars(stmt).first()

    def save_approval(self, approval: UserApproval) -> UserApproval:
        self.db.add(approval)
        self.db.flush()
        return approval

    # Sessions
    def create_session(
        self,
        user_id: int,
        refresh_token_hash: str,
        expires_at: datetime,
        remember_me: bool = False,
        ip_address: Optional[str] = None,
        user_agent: Optional[str] = None,
    ) -> UserSession:
        session = UserSession(
            user_id=user_id,
            refresh_token_hash=refresh_token_hash,
            expires_at=expires_at,
            remember_me=remember_me,
            ip_address=ip_address,
            user_agent=user_agent,
            is_revoked=False,
        )
        self.db.add(session)
        self.db.flush()
        return session

    def get_active_session_by_hash(self, token_hash: str) -> Optional[UserSession]:
        stmt = select(UserSession).where(
            UserSession.refresh_token_hash == token_hash,
            UserSession.is_revoked.is_(False),
            UserSession.expires_at > datetime.now(timezone.utc),
        )
        return self.db.scalars(stmt).first()

    def revoke_session_by_hash(self, token_hash: str) -> None:
        stmt = (
            update(UserSession)
            .where(UserSession.refresh_token_hash == token_hash)
            .values(is_revoked=True, revoked_at=datetime.now(timezone.utc))
        )
        self.db.execute(stmt)
        self.db.flush()

    def revoke_all_sessions_for_user(self, user_id: int) -> None:
        stmt = (
            update(UserSession)
            .where(UserSession.user_id == user_id, UserSession.is_revoked.is_(False))
            .values(is_revoked=True, revoked_at=datetime.now(timezone.utc))
        )
        self.db.execute(stmt)
        self.db.flush()

    # Password Reset Tokens
    def save_reset_token(self, token: PasswordResetToken) -> PasswordResetToken:
        self.db.add(token)
        self.db.flush()
        return token

    def get_reset_token_for_update(self, token_hash: str) -> Optional[PasswordResetToken]:
        stmt = (
            select(PasswordResetToken)
            .where(PasswordResetToken.token_hash == token_hash)
            .with_for_update()
            .options(selectinload(PasswordResetToken.user))
        )
        return self.db.scalars(stmt).first()

    def invalidate_active_reset_tokens(self, user_id: int) -> None:
        now = datetime.now(timezone.utc)
        stmt = (
            update(PasswordResetToken)
            .where(
                PasswordResetToken.user_id == user_id,
                PasswordResetToken.used_at.is_(None),
                PasswordResetToken.expires_at > now,
            )
            .values(used_at=now)
        )
        self.db.execute(stmt)
        self.db.flush()

    # Rate Limiter
    def check_and_update_rate_limit(self, request_key: str, max_limit: int, window_minutes: int) -> bool:
        now = datetime.now(timezone.utc)
        record = self.db.get(PasswordResetRateLimit, request_key)

        if not record:
            new_record = PasswordResetRateLimit(
                request_key=request_key,
                window_started_at=now,
                request_count=1,
            )
            self.db.add(new_record)
            self.db.flush()
            return True

        # Check if window expired
        if now - record.window_started_at.replace(tzinfo=timezone.utc if record.window_started_at.tzinfo is None else None) > timedelta(minutes=window_minutes):
            record.window_started_at = now
            record.request_count = 1
            self.db.flush()
            return True

        if record.request_count >= max_limit:
            return False

        record.request_count += 1
        self.db.flush()
        return True
