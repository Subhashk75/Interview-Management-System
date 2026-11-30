from datetime import date, datetime, timedelta, timezone
from decimal import Decimal
import math
from typing import List, Optional
from fastapi import HTTPException, status
from sqlalchemy import func, or_, select
from sqlalchemy.orm import Session, selectinload

from app.models.leave import Holiday, LeaveApplication, LeaveApproval, holiday_departments
from app.models.notification import Notification
from app.models.user import Department, User
from app.repositories.user_repository import UserRepository
from app.schemas.common import PageResponse
from app.schemas.leave import (
    HolidayDto,
    HolidayRequest,
    LeaveApplicationDto,
    LeaveApprovalDto,
    LeaveApprovalRequest,
)
from app.services.audit_service import AuditService


class LeaveService:
    def __init__(self, db: Session):
        self.db = db
        self.user_repo = UserRepository(db)

    def holiday_to_dto(self, h: Holiday) -> HolidayDto:
        dept_names = [d.name for d in h.applicable_departments]
        return HolidayDto(
            id=h.id,
            name=h.name,
            holidayDate=h.holiday_date,
            isRecurring=h.is_recurring,
            appliesToAll=h.applies_to_all,
            departmentNames=dept_names,
        )

    def leave_to_dto(self, l: LeaveApplication) -> LeaveApplicationDto:
        approvals = [
            LeaveApprovalDto(
                id=a.id,
                approverId=a.approver.id,
                approverName=a.approver.full_name,
                status=a.status,
                remarks=a.remarks,
                stepNumber=a.step_number,
                actionTimestamp=a.action_timestamp,
            )
            for a in l.approvals
        ]

        return LeaveApplicationDto(
            id=l.id,
            userId=l.user.id,
            employeeName=l.user.full_name,
            employeeEmail=l.user.email,
            departmentName=l.user.department.name if l.user.department else None,
            leaveType=l.leave_type,
            startDate=l.start_date,
            endDate=l.end_date,
            totalDays=l.total_days,
            reason=l.reason,
            status=l.status,
            createdAt=l.created_at,
            approvals=approvals,
        )

    # --- Holidays ---

    def create_holiday(self, request: HolidayRequest, actor: User) -> HolidayDto:
        existing = (
            self.db.query(Holiday)
            .filter(
                Holiday.holiday_date == request.holidayDate,
                func.lower(Holiday.name) == request.name.strip().lower(),
            )
            .first()
        )
        if existing:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="A holiday on this date with this name already exists",
            )

        departments: List[Department] = []
        if not request.appliesToAll and request.departmentIds:
            departments = (
                self.db.query(Department)
                .filter(Department.id.in_(request.departmentIds))
                .all()
            )

        holiday = Holiday(
            name=request.name.strip(),
            holiday_date=request.holidayDate,
            is_recurring=request.isRecurring,
            applies_to_all=request.appliesToAll,
            created_by=actor.id,
            applicable_departments=departments,
        )
        self.db.add(holiday)
        self.db.commit()
        self.db.refresh(holiday)

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="HOLIDAY_CREATED",
            entity_type="HOLIDAY",
            entity_id=holiday.id,
            details={"name": holiday.name, "date": str(holiday.holiday_date)},
        )
        self.db.commit()

        return self.holiday_to_dto(holiday)

    def get_holidays(
        self, start_date: Optional[date] = None, end_date: Optional[date] = None
    ) -> List[HolidayDto]:
        stmt = (
            select(Holiday)
            .options(selectinload(Holiday.applicable_departments))
            .order_by(Holiday.holiday_date.asc())
        )
        if start_date:
            stmt = stmt.where(Holiday.holiday_date >= start_date)
        if end_date:
            stmt = stmt.where(Holiday.holiday_date <= end_date)

        holidays = self.db.scalars(stmt).all()
        return [self.holiday_to_dto(h) for h in holidays]

    def delete_holiday(self, holiday_id: int, actor: User) -> None:
        holiday = self.db.get(Holiday, holiday_id)
        if not holiday:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Holiday not found with id: {holiday_id}",
            )
        self.db.delete(holiday)
        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "HR",
            action="HOLIDAY_DELETED",
            entity_type="HOLIDAY",
            entity_id=holiday_id,
        )
        self.db.commit()

    # --- Leave Applications ---

    def apply_for_leave(
        self, request: LeaveApplicationRequest, actor: User
    ) -> LeaveApplicationDto:
        if request.startDate > request.endDate:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="Leave start date cannot be after end date",
            )

        # 1. Prevent overlapping leaves
        overlap = (
            self.db.query(LeaveApplication)
            .filter(
                LeaveApplication.user_id == actor.id,
                LeaveApplication.status.not_in(["REJECTED", "CANCELLED"]),
                LeaveApplication.start_date <= request.endDate,
                LeaveApplication.end_date >= request.startDate,
            )
            .first()
        )
        if overlap:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="You already have an active or pending leave application covering these dates",
            )

        # 2. Count working days (skip weekends & holidays)
        dept_id = actor.department_id
        working_days_count = 0
        current = request.startDate
        while current <= request.endDate:
            is_weekend = current.isoweekday() in {6, 7}
            is_holiday = self._is_date_holiday(current, dept_id)
            if not is_weekend and not is_holiday:
                working_days_count += 1
            current += timedelta(days=1)

        if working_days_count == 0:
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail="The selected leave dates contain only weekends or company holidays. Leave application is not required.",
            )

        leave_app = LeaveApplication(
            user_id=actor.id,
            leave_type=request.leaveType.strip().upper(),
            start_date=request.startDate,
            end_date=request.endDate,
            total_days=Decimal(working_days_count),
            reason=request.reason,
            status="PENDING",
        )
        self.db.add(leave_app)
        self.db.commit()

        loaded = (
            self.db.query(LeaveApplication)
            .filter(LeaveApplication.id == leave_app.id)
            .options(
                selectinload(LeaveApplication.user).selectinload(User.department),
                selectinload(LeaveApplication.approvals).selectinload(LeaveApproval.approver),
            )
            .first()
        )

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "USER",
            action="LEAVE_APPLIED",
            entity_type="LEAVE_APPLICATION",
            entity_id=loaded.id,
            details={"totalDays": working_days_count, "startDate": str(request.startDate)},
        )
        self.db.commit()

        return self.leave_to_dto(loaded)

    def get_my_leaves(
        self, actor: User, page: int = 0, size: int = 10
    ) -> PageResponse[LeaveApplicationDto]:
        stmt = (
            select(LeaveApplication)
            .where(LeaveApplication.user_id == actor.id)
            .options(
                selectinload(LeaveApplication.user).selectinload(User.department),
                selectinload(LeaveApplication.approvals).selectinload(LeaveApproval.approver),
            )
            .order_by(LeaveApplication.created_at.desc())
        )

        count_stmt = select(func.count(LeaveApplication.id)).where(
            LeaveApplication.user_id == actor.id
        )
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        leaves = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.leave_to_dto(l) for l in leaves],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def getAllLeaves(
        self, status_name: Optional[str] = None, page: int = 0, size: int = 10
    ) -> PageResponse[LeaveApplicationDto]:
        stmt = (
            select(LeaveApplication)
            .options(
                selectinload(LeaveApplication.user).selectinload(User.department),
                selectinload(LeaveApplication.approvals).selectinload(LeaveApproval.approver),
            )
            .order_by(LeaveApplication.created_at.desc())
        )

        if status_name:
            stmt = stmt.where(
                func.upper(LeaveApplication.status) == status_name.strip().upper()
            )

        count_stmt = select(func.count()).select_from(stmt.subquery())
        total_elements = self.db.scalar(count_stmt) or 0

        stmt = stmt.offset(page * size).limit(size)
        leaves = self.db.scalars(stmt).all()

        total_pages = math.ceil(total_elements / size) if size > 0 else 1
        return PageResponse(
            content=[self.leave_to_dto(l) for l in leaves],
            pageNumber=page,
            pageSize=size,
            totalElements=total_elements,
            totalPages=total_pages,
            last=(page + 1) >= total_pages,
        )

    def evaluate_leave(
        self, leave_id: int, request: LeaveApprovalRequest, actor: User
    ) -> LeaveApplicationDto:
        app = (
            self.db.query(LeaveApplication)
            .filter(LeaveApplication.id == leave_id)
            .options(
                selectinload(LeaveApplication.user).selectinload(User.department),
                selectinload(LeaveApplication.approvals).selectinload(LeaveApproval.approver),
            )
            .first()
        )
        if not app:
            raise HTTPException(
                status_code=status.HTTP_404_NOT_FOUND,
                detail=f"Leave application not found: {leave_id}",
            )

        if app.status.upper() != "PENDING":
            raise HTTPException(
                status_code=status.HTTP_400_BAD_REQUEST,
                detail=f"Leave application has already been processed with status: {app.status}",
            )

        new_status = "APPROVED" if request.approve else "REJECTED"
        app.status = new_status

        approval = LeaveApproval(
            leave_application_id=app.id,
            approver_id=actor.id,
            status=new_status,
            remarks=request.remarks,
            step_number=len(app.approvals) + 1,
            action_timestamp=datetime.now(timezone.utc),
        )
        self.db.add(approval)

        notif = Notification(
            recipient_id=app.user_id,
            type=f"LEAVE_{new_status}",
            title=f"Leave Application {new_status}",
            message=f"Your leave request for {app.start_date} to {app.end_date} was {new_status.lower()} by {actor.full_name}",
            reference_entity_type="LEAVE_APPLICATION",
            reference_entity_id=app.id,
        )
        self.db.add(notif)
        self.db.commit()

        AuditService.log(
            self.db,
            actor_id=actor.id,
            actor_username=actor.username,
            actor_role=actor.role.name if actor.role else "MANAGER",
            action=f"LEAVE_{new_status}",
            entity_type="LEAVE_APPLICATION",
            entity_id=app.id,
            details={"status": new_status, "employee": app.user.email},
        )
        self.db.commit()
        self.db.refresh(app)

        return self.leave_to_dto(app)

    def _is_date_holiday(self, check_date: date, dept_id: Optional[int]) -> bool:
        stmt = (
            select(Holiday)
            .where(
                Holiday.holiday_date == check_date,
                or_(
                    Holiday.applies_to_all.is_(True),
                    Holiday.id.in_(
                        select(holiday_departments.c.holiday_id).where(
                            holiday_departments.c.department_id == dept_id
                        )
                    )
                    if dept_id
                    else False,
                ),
            )
        )
        return (self.db.scalar(select(func.count()).select_from(stmt.subquery())) or 0) > 0
