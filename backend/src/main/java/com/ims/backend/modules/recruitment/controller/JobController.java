package com.ims.backend.modules.recruitment.controller;

import com.ims.backend.common.ApiResponse;
import com.ims.backend.common.PageResponse;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.recruitment.dto.*;
import com.ims.backend.modules.recruitment.service.JobService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/v1/jobs")
@RequiredArgsConstructor
@Tag(name = "Recruitment & Job Management", description = "Endpoints for job postings, candidate applications, and hiring pipeline stage transitions")
public class JobController {

    private final JobService jobService;

    @PostMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Create a new job requisition (Admin/HR only)")
    public ResponseEntity<ApiResponse<JobPostingDto>> createJob(
            @Valid @RequestBody CreateJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobPostingDto job = jobService.createJob(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job posting created successfully", job));
    }

    @PutMapping("/{id}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Update job requisition details, salary, or publication status")
    public ResponseEntity<ApiResponse<JobPostingDto>> updateJob(
            @PathVariable Long id,
            @Valid @RequestBody UpdateJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobPostingDto job = jobService.updateJob(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Job posting updated successfully", job));
    }

    @GetMapping("/public")
    @Operation(summary = "Browse published job listings (Public candidate-facing)")
    public ResponseEntity<ApiResponse<PageResponse<JobPostingDto>>> getPublicJobs(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("publishedAt").descending());
        PageResponse<JobPostingDto> jobs = jobService.getPublicJobs(pageable);
        return ResponseEntity.ok(ApiResponse.success("Published jobs retrieved successfully", jobs));
    }

    @GetMapping
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR', 'ROLE_MANAGER', 'MANAGER')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Search internal job requisitions with status/department filters")
    public ResponseEntity<ApiResponse<PageResponse<JobPostingDto>>> searchJobs(
            @RequestParam(required = false) String status,
            @RequestParam(required = false) Long departmentId,
            @RequestParam(required = false) String search,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("createdAt").descending());
        PageResponse<JobPostingDto> jobs = jobService.searchJobs(status, departmentId, search, pageable);
        return ResponseEntity.ok(ApiResponse.success("Jobs retrieved successfully", jobs));
    }

    @GetMapping("/{id}")
    @Operation(summary = "Get detailed job specification by ID")
    public ResponseEntity<ApiResponse<JobPostingDto>> getJobById(@PathVariable Long id) {
        JobPostingDto job = jobService.getJobById(id);
        return ResponseEntity.ok(ApiResponse.success("Job retrieved successfully", job));
    }

    // --- Candidate Applications ---

    @PostMapping("/{jobId}/apply")
    @Operation(summary = "Apply for a published job position (Candidate/Public)")
    public ResponseEntity<ApiResponse<JobApplicationDto>> applyForJob(
            @PathVariable Long jobId,
            @Valid @RequestBody ApplyJobRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobApplicationDto application = jobService.applyForJob(jobId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Job application submitted successfully", application));
    }

    @GetMapping("/{jobId}/applications")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR', 'ROLE_MANAGER', 'MANAGER')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "View candidate applications for a specific job requisition")
    public ResponseEntity<ApiResponse<PageResponse<JobApplicationDto>>> getApplications(
            @PathVariable Long jobId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size
    ) {
        Pageable pageable = PageRequest.of(page, size, Sort.by("appliedAt").descending());
        PageResponse<JobApplicationDto> applications = jobService.getApplicationsForJob(jobId, pageable);
        return ResponseEntity.ok(ApiResponse.success("Applications retrieved successfully", applications));
    }

    @PatchMapping("/applications/{applicationId}/status")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @SecurityRequirement(name = "Bearer Authentication")
    @Operation(summary = "Update candidate application stage (APPLIED, SCREENING, INTERVIEWING, OFFERED, HIRED, REJECTED)")
    public ResponseEntity<ApiResponse<JobApplicationDto>> updateApplicationStatus(
            @PathVariable Long applicationId,
            @RequestParam String status,
            @RequestParam(required = false) String rejectionReason,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        JobApplicationDto updated = jobService.updateApplicationStatus(applicationId, status, rejectionReason, principal);
        return ResponseEntity.ok(ApiResponse.success("Application status updated to " + status, updated));
    }
}
