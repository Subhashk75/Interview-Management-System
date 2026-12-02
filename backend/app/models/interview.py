from datetime import datetime
from decimal import Decimal
from typing import TYPE_CHECKING, List, Optional
from sqlalchemy import (
    BigInteger,
    Boolean,
    DateTime,
    ForeignKey,
    Integer,
    Numeric,
    String,
    Text,
    UniqueConstraint,
    func,
)
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.database.base import Base, BaseEntity

if TYPE_CHECKING:
    from app.models.job import JobApplication, JobPosting
    from app.models.user import User


class InterviewRound(Base, BaseEntity):
    __tablename__ = "interview_rounds"
    __table_args__ = (
        UniqueConstraint("job_id", "round_order", name="uk_job_round_order"),
    )

    job_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("job_postings.id", ondelete="CASCADE"), nullable=False
    )
    round_order: Mapped[int] = mapped_column(Integer, nullable=False)
    name: Mapped[str] = mapped_column(String(100), nullable=False)
    type: Mapped[str] = mapped_column(String(30), nullable=False, default="ONLINE")
    description: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    duration_minutes: Mapped[int] = mapped_column(Integer, nullable=False, default=60)
    passing_score: Mapped[Optional[Decimal]] = mapped_column(
        Numeric(3, 2), nullable=True
    )

    job: Mapped["JobPosting"] = relationship("JobPosting", back_populates="rounds")
    interviews: Mapped[List["Interview"]] = relationship(
        "Interview", back_populates="round"
    )


class Interview(Base, BaseEntity):
    __tablename__ = "interviews"

    application_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("job_applications.id", ondelete="RESTRICT"), nullable=False
    )
    round_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("interview_rounds.id", ondelete="RESTRICT"), nullable=False
    )
    scheduled_start_time: Mapped[datetime] = mapped_column(DateTime, nullable=False)
    scheduled_end_time: Mapped[datetime] = mapped_column(DateTime, nullable=False)
    interview_type: Mapped[str] = mapped_column(
        String(30), nullable=False, default="ONLINE"
    )
    meeting_link: Mapped[Optional[str]] = mapped_column(String(500), nullable=True)
    location: Mapped[Optional[str]] = mapped_column(String(255), nullable=True)
    status: Mapped[str] = mapped_column(String(30), nullable=False, default="SCHEDULED")
    cancellation_reason: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    rescheduled_from_id: Mapped[Optional[int]] = mapped_column(
        BigInteger, ForeignKey("interviews.id", ondelete="SET NULL"), nullable=True
    )
    created_by: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    version: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)

    application: Mapped["JobApplication"] = relationship(
        "JobApplication", back_populates="interviews"
    )
    round: Mapped["InterviewRound"] = relationship(
        "InterviewRound", back_populates="interviews"
    )
    rescheduled_from: Mapped[Optional["Interview"]] = relationship(
        "Interview", remote_side="Interview.id"
    )
    scheduler: Mapped["User"] = relationship("User")
    assignments: Mapped[List["InterviewAssignment"]] = relationship(
        "InterviewAssignment",
        back_populates="interview",
        cascade="all, delete-orphan",
    )
    feedbacks: Mapped[List["InterviewFeedback"]] = relationship(
        "InterviewFeedback",
        back_populates="interview",
        cascade="all, delete-orphan",
    )


class InterviewAssignment(Base, BaseEntity):
    __tablename__ = "interview_assignments"
    __table_args__ = (
        UniqueConstraint(
            "interview_id", "interviewer_id", name="uk_interview_interviewer"
        ),
    )

    interview_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("interviews.id", ondelete="CASCADE"), nullable=False
    )
    interviewer_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    is_lead: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    status: Mapped[str] = mapped_column(String(30), nullable=False, default="ASSIGNED")

    interview: Mapped["Interview"] = relationship(
        "Interview", back_populates="assignments"
    )
    interviewer: Mapped["User"] = relationship("User")


class InterviewFeedback(Base, BaseEntity):
    __tablename__ = "interview_feedback"
    __table_args__ = (
        UniqueConstraint(
            "interview_id", "interviewer_id", name="uk_feedback_interview_interviewer"
        ),
    )

    interview_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("interviews.id", ondelete="CASCADE"), nullable=False
    )
    interviewer_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="RESTRICT"), nullable=False
    )
    technical_rating: Mapped[Decimal] = mapped_column(Numeric(3, 2), nullable=False)
    communication_rating: Mapped[Decimal] = mapped_column(Numeric(3, 2), nullable=False)
    problem_solving_rating: Mapped[Decimal] = mapped_column(
        Numeric(3, 2), nullable=False
    )
    cultural_fit_rating: Mapped[Decimal] = mapped_column(Numeric(3, 2), nullable=False)
    overall_rating: Mapped[Decimal] = mapped_column(Numeric(3, 2), nullable=False)
    recommendation: Mapped[str] = mapped_column(String(30), nullable=False)
    strengths: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    weaknesses: Mapped[Optional[str]] = mapped_column(Text, nullable=True)
    detailed_notes: Mapped[str] = mapped_column(Text, nullable=False)
    submitted_at: Mapped[datetime] = mapped_column(
        DateTime, nullable=False, default=func.now()
    )
    is_submitted: Mapped[bool] = mapped_column(Boolean, nullable=False, default=True)
    version: Mapped[int] = mapped_column(BigInteger, nullable=False, default=0)

    interview: Mapped["Interview"] = relationship(
        "Interview", back_populates="feedbacks"
    )
    interviewer: Mapped["User"] = relationship("User")
