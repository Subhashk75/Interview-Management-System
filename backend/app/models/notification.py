from datetime import datetime
from typing import TYPE_CHECKING, Optional
from sqlalchemy import BigInteger, Boolean, DateTime, ForeignKey, String, Text
from sqlalchemy.orm import Mapped, mapped_column, relationship
from app.database.base import Base, BaseEntity

if TYPE_CHECKING:
    from app.models.user import User


class Notification(Base, BaseEntity):
    __tablename__ = "notifications"

    recipient_id: Mapped[int] = mapped_column(
        BigInteger, ForeignKey("users.id", ondelete="CASCADE"), nullable=False
    )
    type: Mapped[str] = mapped_column(String(50), nullable=False)
    title: Mapped[str] = mapped_column(String(200), nullable=False)
    message: Mapped[str] = mapped_column(Text, nullable=False)
    reference_entity_type: Mapped[Optional[str]] = mapped_column(
        String(50), nullable=True
    )
    reference_entity_id: Mapped[Optional[int]] = mapped_column(
        BigInteger, nullable=True
    )
    is_read: Mapped[bool] = mapped_column(Boolean, nullable=False, default=False)
    read_at: Mapped[Optional[datetime]] = mapped_column(DateTime, nullable=True)

    recipient: Mapped["User"] = relationship("User")
