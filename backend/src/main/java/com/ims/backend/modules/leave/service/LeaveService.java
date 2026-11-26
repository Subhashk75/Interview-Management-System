package com.ims.backend.modules.leave.service;

import com.ims.backend.common.PageResponse;
import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.audit.service.AuditService;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.leave.dto.*;
import com.ims.backend.modules.leave.entity.Holiday;
import com.ims.backend.modules.leave.entity.LeaveApplication;
import com.ims.backend.modules.leave.entity.LeaveApproval;
import com.ims.backend.modules.leave.repository.HolidayRepository;
import com.ims.backend.modules.leave.repository.LeaveApplicationRepository;
import com.ims.backend.modules.leave.repository.LeaveApprovalRepository;
import com.ims.backend.modules.notifications.entity.Notification;
import com.ims.backend.modules.notifications.repository.NotificationRepository;
import com.ims.backend.modules.users.entity.Department;
import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.repository.DepartmentRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.util.*;
import java.util.stream.Collectors;

@Slf4j
@Service
@RequiredArgsConstructor
public class LeaveService {

    private final HolidayRepository holidayRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final LeaveApprovalRepository leaveApprovalRepository;
    private final UserRepository userRepository;
    private final DepartmentRepository departmentRepository;
    private final NotificationRepository notificationRepository;
    private final AuditService auditService;

    // --- Holiday Operations ---

    @Transactional
    public HolidayDto createHoliday(HolidayRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can create company holidays");
        }

        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        Set<Department> departments = new HashSet<>();
        if (!request.isAppliesToAll() && request.getDepartmentIds() != null) {
            departments.addAll(departmentRepository.findAllById(request.getDepartmentIds()));
        }

        Holiday holiday = Holiday.builder()
                .name(request.getName().trim())
                .holidayDate(request.getHolidayDate())
                .isRecurring(request.isRecurring())
                .appliesToAll(request.isAppliesToAll())
                .applicableDepartments(departments)
                .createdBy(user)
                .build();

        Holiday saved = holidayRepository.save(holiday);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "HOLIDAY_CREATED", "HOLIDAY", saved.getId(),
                Map.of("name", saved.getName(), "date", saved.getHolidayDate().toString()), null
        );

        return mapToHolidayDto(saved);
    }

    @Transactional(readOnly = true)
    public List<HolidayDto> getHolidays(LocalDate startDate, LocalDate endDate) {
        LocalDate start = startDate != null ? startDate : LocalDate.now().withDayOfYear(1);
        LocalDate end = endDate != null ? endDate : LocalDate.now().withDayOfYear(LocalDate.now().lengthOfYear());
        return holidayRepository.findByHolidayDateBetween(start, end).stream()
                .map(this::mapToHolidayDto)
                .toList();
    }

    @Transactional
    public void deleteHoliday(Long holidayId, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can delete company holidays");
        }
        Holiday holiday = holidayRepository.findById(holidayId)
                .orElseThrow(() -> new ResourceNotFoundException("Holiday", "id", holidayId));
        holidayRepository.delete(holiday);
    }

    // --- Leave Application Operations ---

    @Transactional
    public LeaveApplicationDto applyForLeave(LeaveApplicationRequest request, UserPrincipal actor) {
        if (request.getStartDate().isAfter(request.getEndDate())) {
            throw new BadRequestException("Leave start date cannot be after end date");
        }

        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // 1. Prevent overlapping leaves
        boolean hasOverlap = leaveApplicationRepository.hasOverlappingLeave(
                user.getId(), request.getStartDate(), request.getEndDate(), null
        );
        if (hasOverlap) {
            throw new BadRequestException("You already have an active or pending leave application covering these dates");
        }

        // 2. Validate dates against working schedule and company holidays
        Long departmentId = user.getDepartment() != null ? user.getDepartment().getId() : null;
        int workingDaysCount = 0;
        LocalDate current = request.getStartDate();
        while (!current.isAfter(request.getEndDate())) {
            boolean isWeekend = (current.getDayOfWeek() == DayOfWeek.SATURDAY || current.getDayOfWeek() == DayOfWeek.SUNDAY);
            boolean isHoliday = holidayRepository.isDateHoliday(current, departmentId);

            if (!isWeekend && !isHoliday) {
                workingDaysCount++;
            }
            current = current.plusDays(1);
        }

        if (workingDaysCount == 0) {
            throw new BadRequestException("The selected leave dates contain only weekends or company holidays. Leave application is not required.");
        }

        LeaveApplication leaveApplication = LeaveApplication.builder()
                .user(user)
                .leaveType(request.getLeaveType().toUpperCase())
                .startDate(request.getStartDate())
                .endDate(request.getEndDate())
                .totalDays(BigDecimal.valueOf(workingDaysCount))
                .reason(request.getReason())
                .status("PENDING")
                .build();

        LeaveApplication saved = leaveApplicationRepository.save(leaveApplication);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "LEAVE_APPLIED", "LEAVE_APPLICATION", saved.getId(),
                Map.of("totalDays", workingDaysCount, "startDate", request.getStartDate().toString()), null
        );

        return mapToLeaveApplicationDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<LeaveApplicationDto> getMyLeaves(UserPrincipal actor, Pageable pageable) {
        Page<LeaveApplicationDto> page = leaveApplicationRepository.findByUser_Id(actor.getId(), pageable)
                .map(this::mapToLeaveApplicationDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<LeaveApplicationDto> getAllLeaves(String status, Pageable pageable) {
        Page<LeaveApplication> page = status != null
                ? leaveApplicationRepository.findByStatus(status, pageable)
                : leaveApplicationRepository.findAll(pageable);
        return PageResponse.from(page.map(this::mapToLeaveApplicationDto));
    }

    @Transactional
    public LeaveApplicationDto approveOrRejectLeave(Long leaveId, LeaveApprovalRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR && actor.getRole() != UserRole.MANAGER) {
            throw new UnauthorizedException("Unauthorized to evaluate leave applications");
        }

        LeaveApplication application = leaveApplicationRepository.findById(leaveId)
                .orElseThrow(() -> new ResourceNotFoundException("Leave application not found: " + leaveId));

        if (!"PENDING".equalsIgnoreCase(application.getStatus())) {
            throw new BadRequestException("Leave application has already been processed with status: " + application.getStatus());
        }

        User approver = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Approver not found"));

        String newStatus = Boolean.TRUE.equals(request.getApprove()) ? "APPROVED" : "REJECTED";
        application.setStatus(newStatus);
        LeaveApplication saved = leaveApplicationRepository.save(application);

        // Record Approval History
        LeaveApproval approval = LeaveApproval.builder()
                .leaveApplication(saved)
                .approver(approver)
                .status(newStatus)
                .remarks(request.getRemarks())
                .stepNumber(saved.getApprovals().size() + 1)
                .actionTimestamp(Instant.now())
                .build();
        leaveApprovalRepository.save(approval);

        // Notify Employee
        notificationRepository.save(Notification.builder()
                .recipient(application.getUser())
                .type(Boolean.TRUE.equals(request.getApprove()) ? "LEAVE_APPROVED" : "LEAVE_REJECTED")
                .title("Leave Application " + newStatus)
                .message("Your leave request for " + application.getStartDate() + " to " + application.getEndDate() + " was " + newStatus.toLowerCase() + " by " + approver.getFullName())
                .referenceEntityType("LEAVE_APPLICATION")
                .referenceEntityId(application.getId())
                .build());

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "LEAVE_" + newStatus, "LEAVE_APPLICATION", saved.getId(),
                Map.of("status", newStatus, "employee", application.getUser().getEmail()), null
        );

        return mapToLeaveApplicationDto(saved);
    }

    private HolidayDto mapToHolidayDto(Holiday holiday) {
        return HolidayDto.builder()
                .id(holiday.getId())
                .name(holiday.getName())
                .holidayDate(holiday.getHolidayDate())
                .isRecurring(holiday.isRecurring())
                .appliesToAll(holiday.isAppliesToAll())
                .departmentNames(holiday.getApplicableDepartments().stream().map(Department::getName).collect(Collectors.toSet()))
                .build();
    }

    private LeaveApplicationDto mapToLeaveApplicationDto(LeaveApplication app) {
        List<LeaveApprovalDto> approvalDtos = app.getApprovals().stream()
                .map(a -> LeaveApprovalDto.builder()
                        .id(a.getId())
                        .approverId(a.getApprover().getId())
                        .approverName(a.getApprover().getFullName())
                        .status(a.getStatus())
                        .remarks(a.getRemarks())
                        .stepNumber(a.getStepNumber())
                        .actionTimestamp(a.getActionTimestamp())
                        .build())
                .toList();

        return LeaveApplicationDto.builder()
                .id(app.getId())
                .userId(app.getUser().getId())
                .employeeName(app.getUser().getFullName())
                .employeeEmail(app.getUser().getEmail())
                .departmentName(app.getUser().getDepartment() != null ? app.getUser().getDepartment().getName() : null)
                .leaveType(app.getLeaveType())
                .startDate(app.getStartDate())
                .endDate(app.getEndDate())
                .totalDays(app.getTotalDays())
                .reason(app.getReason())
                .status(app.getStatus())
                .createdAt(app.getCreatedAt())
                .approvals(approvalDtos)
                .build();
    }
}
