import logging
from typing import Any, Dict, Optional
from sqlalchemy.orm import Session
from app.models.audit import AuditLog

logger = logging.getLogger("audit_service")


class AuditService:
    @staticmethod
    def log(
        db: Session,
        actor_id: Optional[int],
        actor_username: Optional[str],
        actor_role: Optional[str],
        action: str,
        entity_type: str,
        entity_id: int,
        details: Optional[Dict[str, Any]] = None,
        ip_address: Optional[str] = None,
    ) -> AuditLog:
        try:
            audit_entry = AuditLog(
                actor_id=actor_id,
                actor_username=actor_username,
                actor_role=actor_role,
                action=action,
                entity_type=entity_type,
                entity_id=entity_id,
                details=details,
                ip_address=ip_address,
            )
            db.add(audit_entry)
            db.flush()
            return audit_entry
        except Exception as ex:
            logger.warning(f"Failed to write audit log: {ex}")
            return None
