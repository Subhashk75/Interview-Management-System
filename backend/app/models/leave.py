from datetime import date, datetime
from decimal import Decimal
from typing import TYPE_CHECKING, List, Optional, Set
from sqlalchemy import (
    BigInteger,
    Boolean,
    Column,
    Date,
    DateTime,
    ForeignKey,
    Integer,
    Numeric,
    String,
    Table,
    Text,
    UniqueConstraint,
    func,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.database.base import Base, BaseEntity

if TYPE_CHECKING:
    from app.models.user import Department, User

# Association table for holidays and departments
holiday_departments = Table(
    "holiday_departments",
    Base.metadata,
    Column(
        "holiday_id",
        BigInteger,
        ForeignKey("holidays.id", ondelete="CASCADE"),
        primary_key=True,
    ),
    Column(
        "department_id",
        BigInteger,
        ForeignKey("departments.id", ondelete="CASCADE"),
        primary_key=True,
    ),
)


class Holiday(Base, BaseEntity):
    __tablename__ = "holidays"
    __table_args__ = (
        UniqueConstraint("holiday_date", "name", name="uk_holiday_date_name"),
    )

    name: Mapped[str] = mapped_column(String(100), nullable=False)
    holiday_date: Mapped[date] = mapped_column(Date, nullable=False)
    is_recurring: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    applies_to_all: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    created_by: Mapped[Optional[int]] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="SET NULL"), nullable=True
    )

    creator: Mapped[Optional["User"]] = relationship("User")
    applicable_departments: Mapped[List["Department"]] = relationship(
        "Department", secondary=holiday_departments
    )


class LeaveApplication(Base, BaseEntity):
    __tablename__ = "leave_applications"

    user_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    leave_type: Mapped[str] = mapped_column(String(50), nullable=False)
    start_date: Mapped[date] = mapped_column(Date, nullable=False)
    end_date: Mapped[date] = mapped_column(Date, nullable=False)
    total_days: Mapped[Decimal] = mapped_column(Numeric(4, 1), nullable=False)
    reason: Mapped[str] = mapped_column(Text, nullable=False)
    status: Mapped[str] = mapped_column(String(30), nullable=False, default="PENDING")
    version: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)

    user: Mapped["User"] = relationship("User")
    approvals: Mapped[List["LeaveApproval"]] = relationship(
        "LeaveApproval",
        back_populates="leave_application",
        cascade="all, delete-orphan",
        order_by="LeaveApproval.step_number",
    )


class LeaveApproval(Base, BaseEntity):
    __tablename__ = "leave_approvals"

    leave_application_id: Mapped[int] = mapped_column(
        BigInteger,
        ForeignKey("leave_applications.id", ondelete="CASCADE"),
        nullable=False,
    )
    approver_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    status: Mapped[str] = mapped_column(String(30), nullable=False)
    remarks: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    step_number: Mapped[int] = mapped_column(Integer, nullable=False, default=1)
    action_timestamp: Mapped[datetime] = mapped_column(
        DateTime, nullable=False, default=func.now()
    )

    leave_application: Mapped["LeaveApplication"] = relationship(
        "LeaveApplication", back_populates="approvals"
    )
    approver: Mapped["User"] = relationship("User")
