from datetime import datetime, timezone
from typing import Any, Generic, List, Optional, TypeVar
from pydantic import BaseModel, ConfigDict, Field

T = TypeVar("T")


class ApiResponse(BaseModel, Generic[T]):
    success: bool = True
    status: Optional[str] = "SUCCESS"
    message: Optional[str] = "Success"
    data: Optional[T] = None
    timestamp: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))

    model_config = ConfigDict(populate_by_name=True)


class ValidationErrorItem(BaseModel):
    field: Optional[str] = None
    reason: Optional[str] = None


class ApiErrorResponse(BaseModel):
    success: bool = False
    status: Optional[str] = "ERROR"
    errorCode: str
    message: str
    errors: Optional[List[ValidationErrorItem]] = None
    timestamp: datetime = Field(default_factory=lambda: datetime.now(timezone.utc))

    model_config = ConfigDict(populate_by_name=True)


class PageResponse(BaseModel, Generic[T]):
    content: List[T]
    pageNumber: int
    pageSize: int
    totalElements: int
    totalPages: int
    last: bool

    model_config = ConfigDict(populate_by_name=True)
