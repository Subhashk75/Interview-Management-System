package com.ims.backend.modules.interview.controller;

import com.ims.backend.common.ApiResponse;
import com.ims.backend.common.PageResponse;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.interview.dto.*;
import com.ims.backend.modules.interview.service.InterviewService;
import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.security.SecurityRequirement;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.*;

import java.util.List;

@RestController
@RequestMapping("/api/v1/interviews")
@RequiredArgsConstructor
@Tag(name = "Interview Scheduling & Evaluation", description = "Endpoints for configuring interview rounds, scheduling panels, clash prevention, rescheduling, and scorecards")
@SecurityRequirement(name = "Bearer Authentication")
public class InterviewController {

    private final InterviewService interviewService;

    // --- Interview Rounds ---

    @PostMapping("/rounds/{jobId}")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Configure an interview round for a job opening")
    public ResponseEntity<ApiResponse<InterviewRoundDto>> createRound(
            @PathVariable Long jobId,
            @Valid @RequestBody CreateInterviewRoundRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        InterviewRoundDto round = interviewService.createRound(jobId, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interview round created successfully", round));
    }

    @GetMapping("/rounds/{jobId}")
    @Operation(summary = "Get configured interview rounds for a job")
    public ResponseEntity<ApiResponse<List<InterviewRoundDto>>> getRoundsForJob(@PathVariable Long jobId) {
        List<InterviewRoundDto> rounds = interviewService.getRoundsForJob(jobId);
        return ResponseEntity.ok(ApiResponse.success("Rounds retrieved successfully", rounds));
    }

    // --- Interview Scheduling & Lifecycle ---

    @PostMapping("/schedule")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Schedule a candidate interview with conflict checking (holidays, working hours, leave, clashes)")
    public ResponseEntity<ApiResponse<InterviewDto>> scheduleInterview(
            @Valid @RequestBody ScheduleInterviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        InterviewDto interview = interviewService.scheduleInterview(request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Interview scheduled successfully", interview));
    }

    @PostMapping("/{id}/reschedule")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Reschedule an existing interview to a new slot with full conflict validation")
    public ResponseEntity<ApiResponse<InterviewDto>> rescheduleInterview(
            @PathVariable Long id,
            @Valid @RequestBody RescheduleInterviewRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        InterviewDto interview = interviewService.rescheduleInterview(id, request, principal);
        return ResponseEntity.ok(ApiResponse.success("Interview rescheduled successfully", interview));
    }

    @PostMapping("/{id}/cancel")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Cancel an interview session with documented reason")
    public ResponseEntity<ApiResponse<Void>> cancelInterview(
            @PathVariable Long id,
            @RequestParam String reason,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        interviewService.cancelInterview(id, reason, principal);
        return ResponseEntity.ok(ApiResponse.message("Interview cancelled successfully"));
    }

    // --- Interviewer Views ---

    @GetMapping("/my-assigned")
    @PreAuthorize("hasAnyAuthority('ROLE_INTERVIEWER', 'INTERVIEWER', 'ROLE_MANAGER', 'MANAGER', 'ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR')")
    @Operation(summary = "Get interview sessions assigned to currently authenticated interviewer")
    public ResponseEntity<ApiResponse<PageResponse<InterviewDto>>> getMyAssignedInterviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<InterviewDto> response = interviewService.getMyAssignedInterviews(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Assigned interviews retrieved successfully", response));
    }

    @GetMapping("/my-candidate-interviews")
    @PreAuthorize("hasAnyAuthority('ROLE_CANDIDATE', 'CANDIDATE')")
    @Operation(summary = "Get upcoming and past interview schedules for logged-in candidate")
    public ResponseEntity<ApiResponse<PageResponse<InterviewDto>>> getCandidateInterviews(
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "10") int size,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        Pageable pageable = PageRequest.of(page, size);
        PageResponse<InterviewDto> response = interviewService.getCandidateInterviews(principal, pageable);
        return ResponseEntity.ok(ApiResponse.success("Candidate interviews retrieved successfully", response));
    }

    // --- Feedback & Evaluation ---

    @PostMapping("/{id}/feedback")
    @PreAuthorize("hasAnyAuthority('ROLE_INTERVIEWER', 'INTERVIEWER', 'ROLE_ADMIN', 'ADMIN')")
    @Operation(summary = "Submit structured evaluation scorecard for an interview session")
    public ResponseEntity<ApiResponse<InterviewFeedbackDto>> submitFeedback(
            @PathVariable Long id,
            @Valid @RequestBody SubmitFeedbackRequest request,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        InterviewFeedbackDto feedback = interviewService.submitFeedback(id, request, principal);
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(ApiResponse.success("Feedback submitted successfully", feedback));
    }

    @GetMapping("/{id}/feedback")
    @PreAuthorize("hasAnyAuthority('ROLE_ADMIN', 'ADMIN', 'ROLE_HR', 'HR', 'ROLE_INTERVIEWER', 'INTERVIEWER')")
    @Operation(summary = "View scorecards for an interview (Blind evaluation enforced for interviewers)")
    public ResponseEntity<ApiResponse<List<InterviewFeedbackDto>>> getFeedbackForInterview(
            @PathVariable Long id,
            @AuthenticationPrincipal UserPrincipal principal
    ) {
        List<InterviewFeedbackDto> feedbacks = interviewService.getFeedbackForInterview(id, principal);
        return ResponseEntity.ok(ApiResponse.success("Interview scorecards retrieved successfully", feedbacks));
    }
}
