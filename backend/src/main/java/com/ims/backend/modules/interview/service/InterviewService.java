package com.ims.backend.modules.interview.service;

import com.ims.backend.common.PageResponse;
import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.audit.service.AuditService;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.interview.dto.*;
import com.ims.backend.modules.interview.entity.Interview;
import com.ims.backend.modules.interview.entity.InterviewAssignment;
import com.ims.backend.modules.interview.entity.InterviewFeedback;
import com.ims.backend.modules.interview.entity.InterviewRound;
import com.ims.backend.modules.interview.repository.InterviewAssignmentRepository;
import com.ims.backend.modules.interview.repository.InterviewFeedbackRepository;
import com.ims.backend.modules.interview.repository.InterviewRepository;
import com.ims.backend.modules.interview.repository.InterviewRoundRepository;
import com.ims.backend.modules.leave.repository.HolidayRepository;
import com.ims.backend.modules.leave.repository.LeaveApplicationRepository;
import com.ims.backend.modules.notifications.entity.Notification;
import com.ims.backend.modules.notifications.repository.NotificationRepository;
import com.ims.backend.modules.recruitment.entity.JobApplication;
import com.ims.backend.modules.recruitment.entity.JobPosting;
import com.ims.backend.modules.recruitment.repository.JobApplicationRepository;
import com.ims.backend.modules.recruitment.repository.JobPostingRepository;
import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.entity.WorkingSchedule;
import com.ims.backend.modules.users.repository.UserRepository;
import com.ims.backend.modules.users.repository.WorkingScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.*;

@Slf4j
@Service
@RequiredArgsConstructor
public class InterviewService {

    private final InterviewRepository interviewRepository;
    private final InterviewRoundRepository interviewRoundRepository;
    private final InterviewAssignmentRepository interviewAssignmentRepository;
    private final InterviewFeedbackRepository interviewFeedbackRepository;
    private final JobPostingRepository jobPostingRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final UserRepository userRepository;
    private final WorkingScheduleRepository workingScheduleRepository;
    private final HolidayRepository holidayRepository;
    private final LeaveApplicationRepository leaveApplicationRepository;
    private final NotificationRepository notificationRepository;
    private final AuditService auditService;

    // --- Interview Round Configuration ---

    @Transactional
    public InterviewRoundDto createRound(Long jobId, CreateInterviewRoundRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can configure interview rounds");
        }

        JobPosting job = jobPostingRepository.findByIdAndDeletedAtIsNull(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + jobId));

        InterviewRound round = InterviewRound.builder()
                .job(job)
                .roundOrder(request.getRoundOrder())
                .name(request.getName().trim())
                .type(request.getType())
                .description(request.getDescription())
                .durationMinutes(request.getDurationMinutes())
                .passingScore(request.getPassingScore())
                .build();

        InterviewRound saved = interviewRoundRepository.save(round);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "INTERVIEW_ROUND_CREATED", "ROUND", saved.getId(),
                Map.of("roundName", saved.getName(), "jobId", jobId), null
        );

        return mapToRoundDto(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewRoundDto> getRoundsForJob(Long jobId) {
        return interviewRoundRepository.findByJob_IdOrderByRoundOrderAsc(jobId).stream()
                .map(this::mapToRoundDto)
                .toList();
    }

    // --- Interview Scheduling & Conflict Resolution ---

    @Transactional
    public InterviewDto scheduleInterview(ScheduleInterviewRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can schedule candidate interviews");
        }

        validateTiming(request.getScheduledStartTime(), request.getScheduledEndTime());

        JobApplication application = jobApplicationRepository.findById(request.getApplicationId())
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + request.getApplicationId()));

        InterviewRound round = interviewRoundRepository.findById(request.getRoundId())
                .orElseThrow(() -> new ResourceNotFoundException("Interview round not found: " + request.getRoundId()));

        if (!application.getJob().getId().equals(round.getJob().getId())) {
            throw new BadRequestException("Selected interview round does not belong to the job of this application");
        }

        // 1. Candidate Conflict Check
        if (interviewRepository.hasCandidateConflict(application.getCandidate().getId(), request.getScheduledStartTime(), request.getScheduledEndTime(), null)) {
            throw new BadRequestException("Candidate already has another interview scheduled during this time slot");
        }

        // 2. Validate All Assigned Interviewers
        List<User> interviewers = new ArrayList<>();
        for (Long interviewerId : request.getInterviewerIds()) {
            User interviewer = userRepository.findById(interviewerId)
                    .orElseThrow(() -> new ResourceNotFoundException("Interviewer not found: " + interviewerId));

            validateInterviewerAvailability(interviewer, request.getScheduledStartTime(), request.getScheduledEndTime(), null);
            interviewers.add(interviewer);
        }

        User scheduler = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Scheduler user not found"));

        Interview interview = Interview.builder()
                .application(application)
                .round(round)
                .scheduledStartTime(request.getScheduledStartTime())
                .scheduledEndTime(request.getScheduledEndTime())
                .interviewType(request.getInterviewType())
                .meetingLink(request.getMeetingLink())
                .location(request.getLocation())
                .status("SCHEDULED")
                .createdBy(scheduler)
                .build();

        Interview savedInterview = interviewRepository.save(interview);

        // Assign Interviewers
        Long leadId = request.getLeadInterviewerId() != null
                ? request.getLeadInterviewerId()
                : (interviewers.isEmpty() ? null : interviewers.get(0).getId());

        for (User interviewer : interviewers) {
            InterviewAssignment assignment = InterviewAssignment.builder()
                    .interview(savedInterview)
                    .interviewer(interviewer)
                    .isLead(interviewer.getId().equals(leadId))
                    .status("ASSIGNED")
                    .build();
            interviewAssignmentRepository.save(assignment);
            savedInterview.getAssignments().add(assignment);

            // Notify Interviewer
            notificationRepository.save(Notification.builder()
                    .recipient(interviewer)
                    .type("INTERVIEW_SCHEDULED")
                    .title("New Interview Assigned: " + round.getName())
                    .message("You have been assigned to interview " + application.getCandidate().getFullName() + " on " + request.getScheduledStartTime())
                    .referenceEntityType("INTERVIEW")
                    .referenceEntityId(savedInterview.getId())
                    .build());
        }

        // Update application stage if needed
        if ("APPLIED".equalsIgnoreCase(application.getStatus()) || "SCREENING".equalsIgnoreCase(application.getStatus())) {
            application.setStatus("INTERVIEWING");
            jobApplicationRepository.save(application);
        }

        // Notify Candidate if candidate has a user account
        if (application.getCandidate().getUser() != null) {
            notificationRepository.save(Notification.builder()
                    .recipient(application.getCandidate().getUser())
                    .type("INTERVIEW_SCHEDULED")
                    .title("Interview Scheduled: " + round.getName())
                    .message("Your interview for " + application.getJob().getTitle() + " has been scheduled for " + request.getScheduledStartTime())
                    .referenceEntityType("INTERVIEW")
                    .referenceEntityId(savedInterview.getId())
                    .build());
        }

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "INTERVIEW_SCHEDULED", "INTERVIEW", savedInterview.getId(),
                Map.of("candidate", application.getCandidate().getEmail(), "startTime", request.getScheduledStartTime().toString()), null
        );

        return mapToInterviewDto(savedInterview);
    }

    @Transactional
    public InterviewDto rescheduleInterview(Long interviewId, RescheduleInterviewRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can reschedule interviews");
        }

        validateTiming(request.getNewStartTime(), request.getNewEndTime());

        Interview existing = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + interviewId));

        if ("COMPLETED".equalsIgnoreCase(existing.getStatus()) || "CANCELLED".equalsIgnoreCase(existing.getStatus())) {
            throw new BadRequestException("Cannot reschedule an interview with status: " + existing.getStatus());
        }

        // Validate Candidate
        if (interviewRepository.hasCandidateConflict(existing.getApplication().getCandidate().getId(), request.getNewStartTime(), request.getNewEndTime(), existing.getId())) {
            throw new BadRequestException("Candidate has an interview conflict during the new time slot");
        }

        // Validate existing assigned interviewers against new slot
        for (InterviewAssignment assignment : existing.getAssignments()) {
            validateInterviewerAvailability(assignment.getInterviewer(), request.getNewStartTime(), request.getNewEndTime(), existing.getId());
        }

        // Mark old interview as RESCHEDULED
        existing.setStatus("RESCHEDULED");
        existing.setCancellationReason(request.getReason());
        interviewRepository.save(existing);

        User rescheduler = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User not found"));

        // Create new interview linked to old one
        Interview rescheduled = Interview.builder()
                .application(existing.getApplication())
                .round(existing.getRound())
                .scheduledStartTime(request.getNewStartTime())
                .scheduledEndTime(request.getNewEndTime())
                .interviewType(existing.getInterviewType())
                .meetingLink(request.getNewMeetingLink() != null ? request.getNewMeetingLink() : existing.getMeetingLink())
                .location(existing.getLocation())
                .status("SCHEDULED")
                .rescheduledFrom(existing)
                .createdBy(rescheduler)
                .build();

        Interview saved = interviewRepository.save(rescheduled);

        // Copy assignments
        for (InterviewAssignment oldAssignment : existing.getAssignments()) {
            InterviewAssignment newAssignment = InterviewAssignment.builder()
                    .interview(saved)
                    .interviewer(oldAssignment.getInterviewer())
                    .isLead(oldAssignment.isLead())
                    .status("ASSIGNED")
                    .build();
            interviewAssignmentRepository.save(newAssignment);
            saved.getAssignments().add(newAssignment);

            // Notify
            notificationRepository.save(Notification.builder()
                    .recipient(oldAssignment.getInterviewer())
                    .type("INTERVIEW_RESCHEDULED")
                    .title("Interview Rescheduled: " + existing.getRound().getName())
                    .message("Interview with " + existing.getApplication().getCandidate().getFullName() + " was moved to " + request.getNewStartTime() + ". Reason: " + request.getReason())
                    .referenceEntityType("INTERVIEW")
                    .referenceEntityId(saved.getId())
                    .build());
        }

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "INTERVIEW_RESCHEDULED", "INTERVIEW", saved.getId(),
                Map.of("oldInterviewId", existing.getId(), "newStartTime", request.getNewStartTime().toString()), null
        );

        return mapToInterviewDto(saved);
    }

    @Transactional
    public void cancelInterview(Long interviewId, String reason, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can cancel interviews");
        }

        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + interviewId));

        interview.setStatus("CANCELLED");
        interview.setCancellationReason(reason);
        interviewRepository.save(interview);

        // Notify interviewers
        for (InterviewAssignment assignment : interview.getAssignments()) {
            notificationRepository.save(Notification.builder()
                    .recipient(assignment.getInterviewer())
                    .type("INTERVIEW_CANCELLED")
                    .title("Interview Cancelled: " + interview.getRound().getName())
                    .message("Interview with " + interview.getApplication().getCandidate().getFullName() + " has been cancelled. Reason: " + reason)
                    .referenceEntityType("INTERVIEW")
                    .referenceEntityId(interview.getId())
                    .build());
        }

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "INTERVIEW_CANCELLED", "INTERVIEW", interview.getId(),
                Map.of("reason", reason != null ? reason : ""), null
        );
    }

    // --- Feedback Collection ---

    @Transactional
    public InterviewFeedbackDto submitFeedback(Long interviewId, SubmitFeedbackRequest request, UserPrincipal interviewer) {
        Interview interview = interviewRepository.findById(interviewId)
                .orElseThrow(() -> new ResourceNotFoundException("Interview not found: " + interviewId));

        // Authorization: Verify caller is assigned interviewer
        boolean isAssigned = interviewAssignmentRepository.existsByInterview_IdAndInterviewer_Id(interviewId, interviewer.getId());
        if (!isAssigned && interviewer.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("You are not an assigned interviewer for this interview session");
        }

        // Prevent duplicate feedback from the same interviewer
        if (interviewFeedbackRepository.existsByInterview_IdAndInterviewer_Id(interviewId, interviewer.getId())) {
            throw new BadRequestException("You have already submitted evaluation feedback for this interview");
        }

        User interviewerUser = userRepository.findById(interviewer.getId())
                .orElseThrow(() -> new ResourceNotFoundException("Interviewer user not found"));

        InterviewFeedback feedback = InterviewFeedback.builder()
                .interview(interview)
                .interviewer(interviewerUser)
                .technicalRating(request.getTechnicalRating())
                .communicationRating(request.getCommunicationRating())
                .problemSolvingRating(request.getProblemSolvingRating())
                .culturalFitRating(request.getCulturalFitRating())
                .overallRating(request.getOverallRating())
                .recommendation(request.getRecommendation().toUpperCase())
                .strengths(request.getStrengths())
                .weaknesses(request.getWeaknesses())
                .detailedNotes(request.getDetailedNotes())
                .isSubmitted(true)
                .build();

        InterviewFeedback saved = interviewFeedbackRepository.save(feedback);

        // Mark interview as COMPLETED if all assigned interviewers submitted
        long totalAssignments = interview.getAssignments().size();
        long totalFeedbacks = interviewFeedbackRepository.findByInterview_Id(interviewId).size();
        if (totalFeedbacks >= totalAssignments && !"COMPLETED".equals(interview.getStatus())) {
            interview.setStatus("COMPLETED");
            interviewRepository.save(interview);
        }

        auditService.logAsync(
                interviewer.getId(), interviewer.getUsername(), interviewer.getRole(),
                "FEEDBACK_SUBMITTED", "INTERVIEW_FEEDBACK", saved.getId(),
                Map.of("interviewId", interviewId, "overallRating", saved.getOverallRating()), null
        );

        return mapToFeedbackDto(saved);
    }

    @Transactional(readOnly = true)
    public List<InterviewFeedbackDto> getFeedbackForInterview(Long interviewId, UserPrincipal actor) {
        // Blind feedback rule: Interviewers cannot view others' feedback until their own is submitted
        if (actor.getRole() == UserRole.INTERVIEWER) {
            boolean hasSubmitted = interviewFeedbackRepository.existsByInterview_IdAndInterviewer_Id(interviewId, actor.getId());
            if (!hasSubmitted) {
                throw new UnauthorizedException("You must submit your own feedback scorecard before viewing candidate evaluation notes");
            }
        }

        return interviewFeedbackRepository.findByInterview_Id(interviewId).stream()
                .map(this::mapToFeedbackDto)
                .toList();
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewDto> getMyAssignedInterviews(UserPrincipal interviewer, Pageable pageable) {
        Page<InterviewDto> page = interviewRepository.findAssignedInterviews(interviewer.getId(), pageable)
                .map(this::mapToInterviewDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<InterviewDto> getCandidateInterviews(UserPrincipal candidate, Pageable pageable) {
        Page<InterviewDto> page = interviewRepository.findInterviewsForCandidate(candidate.getId(), pageable)
                .map(this::mapToInterviewDto);
        return PageResponse.from(page);
    }

    // --- Validation Helpers ---

    private void validateTiming(LocalDateTime start, LocalDateTime end) {
        if (start == null || end == null) {
            throw new BadRequestException("Interview start and end timestamps are required");
        }
        if (!start.isBefore(end)) {
            throw new BadRequestException("Interview scheduled start time must be before end time");
        }
    }

    private void validateInterviewerAvailability(User interviewer, LocalDateTime start, LocalDateTime end, Long excludeInterviewId) {
        Long interviewerId = interviewer.getId();
        LocalDate interviewDate = start.toLocalDate();

        // 1. Direct Interview Conflict
        if (interviewRepository.hasInterviewerConflict(interviewerId, start, end, excludeInterviewId)) {
            throw new BadRequestException("Interviewer " + interviewer.getFullName() + " has an overlapping interview scheduled");
        }

        // 2. Company Holiday
        Long deptId = interviewer.getDepartment() != null ? interviewer.getDepartment().getId() : null;
        if (holidayRepository.isDateHoliday(interviewDate, deptId)) {
            throw new BadRequestException("Date " + interviewDate + " is an official company holiday for " + interviewer.getFullName());
        }

        // 3. Approved Leave Application
        if (leaveApplicationRepository.isUserOnApprovedLeaveOnDate(interviewerId, interviewDate)) {
            throw new BadRequestException("Interviewer " + interviewer.getFullName() + " is on approved leave on " + interviewDate);
        }

        // 4. Working Schedule Availability
        int dayOfWeek = interviewDate.getDayOfWeek().getValue(); // 1=Mon, 7=Sun
        Optional<WorkingSchedule> scheduleOpt = workingScheduleRepository.findByUser_IdAndDayOfWeek(interviewerId, dayOfWeek);
        if (scheduleOpt.isPresent()) {
            WorkingSchedule schedule = scheduleOpt.get();
            if (!schedule.isWorkingDay()) {
                throw new BadRequestException(interviewDate.getDayOfWeek() + " is marked as a non-working day for " + interviewer.getFullName());
            }
            if (start.toLocalTime().isBefore(schedule.getStartTime()) || end.toLocalTime().isAfter(schedule.getEndTime())) {
                throw new BadRequestException("Interview time (" + start.toLocalTime() + "-" + end.toLocalTime() + ") falls outside working hours (" + schedule.getStartTime() + "-" + schedule.getEndTime() + ") for " + interviewer.getFullName());
            }
        }
    }

    private InterviewRoundDto mapToRoundDto(InterviewRound round) {
        return InterviewRoundDto.builder()
                .id(round.getId())
                .jobId(round.getJob().getId())
                .roundOrder(round.getRoundOrder())
                .name(round.getName())
                .type(round.getType())
                .description(round.getDescription())
                .durationMinutes(round.getDurationMinutes())
                .passingScore(round.getPassingScore())
                .build();
    }

    private InterviewDto mapToInterviewDto(Interview i) {
        List<InterviewDto.InterviewerAssignmentDto> assignmentDtos = i.getAssignments().stream()
                .map(a -> InterviewDto.InterviewerAssignmentDto.builder()
                        .interviewerId(a.getInterviewer().getId())
                        .interviewerName(a.getInterviewer().getFullName())
                        .interviewerEmail(a.getInterviewer().getEmail())
                        .isLead(a.isLead())
                        .status(a.getStatus())
                        .build())
                .toList();

        List<InterviewFeedbackDto> feedbackDtos = i.getFeedbacks().stream()
                .map(this::mapToFeedbackDto)
                .toList();

        return InterviewDto.builder()
                .id(i.getId())
                .applicationId(i.getApplication().getId())
                .candidateName(i.getApplication().getCandidate().getFullName())
                .candidateEmail(i.getApplication().getCandidate().getEmail())
                .jobTitle(i.getApplication().getJob().getTitle())
                .roundId(i.getRound().getId())
                .roundName(i.getRound().getName())
                .roundOrder(i.getRound().getRoundOrder())
                .scheduledStartTime(i.getScheduledStartTime())
                .scheduledEndTime(i.getScheduledEndTime())
                .interviewType(i.getInterviewType())
                .meetingLink(i.getMeetingLink())
                .location(i.getLocation())
                .status(i.getStatus())
                .cancellationReason(i.getCancellationReason())
                .rescheduledFromId(i.getRescheduledFrom() != null ? i.getRescheduledFrom().getId() : null)
                .interviewers(assignmentDtos)
                .feedbacks(feedbackDtos)
                .createdAt(i.getCreatedAt())
                .build();
    }

    private InterviewFeedbackDto mapToFeedbackDto(InterviewFeedback f) {
        return InterviewFeedbackDto.builder()
                .id(f.getId())
                .interviewId(f.getInterview().getId())
                .interviewerId(f.getInterviewer().getId())
                .interviewerName(f.getInterviewer().getFullName())
                .technicalRating(f.getTechnicalRating())
                .communicationRating(f.getCommunicationRating())
                .problemSolvingRating(f.getProblemSolvingRating())
                .culturalFitRating(f.getCulturalFitRating())
                .overallRating(f.getOverallRating())
                .recommendation(f.getRecommendation())
                .strengths(f.getStrengths())
                .weaknesses(f.getWeaknesses())
                .detailedNotes(f.getDetailedNotes())
                .submittedAt(f.getSubmittedAt())
                .build();
    }
}
