package com.ims.backend.modules.leave.controller;

import com.ims.backend.common.ApiResponse;
import com.ims.backend.common.PageResponse;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.leave.dto.*;
import com.ims.backend.modules.leave.service.LeaveService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequestMapping("/api/v1/leaves")
@RequiredArgsConstructor
@Tag(name = "Leave & Holiday Management", description = "Endpoints for managing company holidays, leave requests, approval hierarchies, and calendars")
@SecurityRequirement(name = "Bearer Authentication")
public class LeaveController {

    private final LeaveService leaveService;

    // --- Holiday Endpoints ---

    @PostMapping("/holidays")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Create a company holiday (Admin/HR only)")
    public ResponseEntity<ApiResponse<HolidayDto>> createHoliday(
            @Valid @RequestBody HolidayRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        HolidayDto holiday = leaveService.createHoliday(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Holiday created successfully", holiday));
    }

    @GetMapping("/holidays")
    @Operation(summary = "Get company holidays within an optional date range")
    public ResponseEntity<ApiResponse<List<HolidayDto>>> getHolidays(
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate startDate,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate endDate
    ) {
        List<HolidayDto> holidays = leaveService.getHolidays(startDate, endDate);
        return ResponseEntity.ok(ApiResponse.success("Holidays retrieved successfully", holidays));
    }

    @DeleteMapping("/holidays/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Delete a company holiday (Admin/HR only)")
    public ResponseEntity<ApiResponse<Void>> deleteHoliday(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        leaveService.deleteHoliday(id, principal);
        return ResponseEntity.ok(ApiResponse.message("Holiday deleted successfully"));
    }

    // --- Leave Application Endpoints ---

    @PostMapping("/applications")
    @Operation(summary = "Apply for leave (validates working days, overlaps, and holidays)")
    public ResponseEntity<ApiResponse<LeaveApplicationDto>> applyForLeave(
            @Valid @RequestBody LeaveApplicationRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        LeaveApplicationDto application = leaveService.applyForLeave(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Leave application submitted successfully", application));
    }

    @GetMapping("/applications/my")
    @Operation(summary = "Get personal leave applications of current logged-in employee")
    public ResponseEntity<ApiResponse<PageResponse<LeaveApplicationDto>>> getMyLeaves(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        PageResponse<LeaveApplicationDto> response = leaveService.getMyLeaves(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Personal leaves retrieved successfully", response));
    }

    @GetMapping("/applications")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR', 'ROLE_MANAGER', 'MANAGER')")
    @Operation(summary = "List all employee leave applications (HR, Manager, Admin)")
    public ResponseEntity<ApiResponse<PageResponse<LeaveApplicationDto>>> getAllLeaves(
            @RequestParam(required = false) String status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        PageResponse<LeaveApplicationDto> response = leaveService.getAllLeaves(status, pageable);
        return ResponseEntity.ok(ApiResponse.success("Leave applications retrieved successfully", response));
    }

    @PostMapping("/applications/{id}/decision")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR', 'ROLE_MANAGER', 'MANAGER')")
    @Operation(summary = "Approve or reject a leave application with remarks")
    public ResponseEntity<ApiResponse<LeaveApplicationDto>> evaluateLeave(
            @PathVariable Long id,
            @Valid @RequestBody LeaveApprovalRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        LeaveApplicationDto evaluated = leaveService.approveOrRejectLeave(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Leave decision recorded successfully", evaluated));
    }
}
