import platform
from datetime import datetime, timezone
from typing import Any, Dict
from fastapi import APIRouter
from app.core.config import settings
from app.schemas.common import ApiResponse

router = APIRouter(prefix="/health", tags=["System Health"])


@router.get("", response_model=ApiResponse[Dict[str, Any]])
def check_health():
    status_data = {
        "status": "UP",
        "service": "ims-backend",
        "version": settings.VERSION,
        "pythonVersion": platform.python_version(),
        "timestamp": datetime.now(timezone.utc).isoformat(),
    }
    return ApiResponse(
        success=True,
        message="IMS Backend is operating normally",
        data=status_data,
    )
