package com.ims.backend.modules.recruitment.service;

import com.ims.backend.common.PageResponse;
import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.audit.service.AuditService;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.recruitment.dto.*;
import com.ims.backend.modules.recruitment.entity.CandidateProfile;
import com.ims.backend.modules.recruitment.entity.JobApplication;
import com.ims.backend.modules.recruitment.entity.JobPosting;
import com.ims.backend.modules.recruitment.repository.CandidateProfileRepository;
import com.ims.backend.modules.recruitment.repository.JobApplicationRepository;
import com.ims.backend.modules.recruitment.repository.JobPostingRepository;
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

import java.time.Instant;
import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class JobService {

    private final JobPostingRepository jobPostingRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final JobApplicationRepository jobApplicationRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Transactional
    public JobPostingDto createJob(CreateJobRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can create job requisitions");
        }

        Department department = departmentRepository.findById(request.getDepartmentId())
                .orElseThrow(() -> new ResourceNotFoundException("Department", "id", request.getDepartmentId()));

        User user = userRepository.findById(actor.getId())
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", actor.getId()));

        JobPosting job = JobPosting.builder()
                .title(request.getTitle().trim())
                .department(department)
                .location(request.getLocation().trim())
                .employmentType(request.getEmploymentType())
                .experienceLevel(request.getExperienceLevel())
                .salaryMin(request.getSalaryMin())
                .salaryMax(request.getSalaryMax())
                .currency(request.getCurrency())
                .description(request.getDescription())
                .requirements(request.getRequirements())
                .status("DRAFT")
                .postedBy(user)
                .build();

        JobPosting saved = jobPostingRepository.save(job);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "JOB_CREATED", "JOB", saved.getId(),
                Map.of("title", saved.getTitle(), "department", department.getName()), null
        );

        return mapToJobPostingDto(saved);
    }

    @Transactional
    public JobPostingDto updateJob(Long id, UpdateJobRequest request, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can update job requisitions");
        }

        JobPosting job = jobPostingRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + id));

        job.setTitle(request.getTitle().trim());
        if (request.getDepartmentId() != null) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department", "id", request.getDepartmentId()));
            job.setDepartment(department);
        }
        if (request.getLocation() != null) job.setLocation(request.getLocation());
        if (request.getEmploymentType() != null) job.setEmploymentType(request.getEmploymentType());
        if (request.getExperienceLevel() != null) job.setExperienceLevel(request.getExperienceLevel());
        if (request.getSalaryMin() != null) job.setSalaryMin(request.getSalaryMin());
        if (request.getSalaryMax() != null) job.setSalaryMax(request.getSalaryMax());
        if (request.getCurrency() != null) job.setCurrency(request.getCurrency());
        if (request.getDescription() != null) job.setDescription(request.getDescription());
        if (request.getRequirements() != null) job.setRequirements(request.getRequirements());

        if (request.getStatus() != null) {
            String newStatus = request.getStatus().toUpperCase();
            if ("PUBLISHED".equals(newStatus) && job.getPublishedAt() == null) {
                job.setPublishedAt(Instant.now());
            } else if ("CLOSED".equals(newStatus) && job.getClosedAt() == null) {
                job.setClosedAt(Instant.now());
            }
            job.setStatus(newStatus);
        }

        JobPosting updated = jobPostingRepository.save(job);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "JOB_UPDATED", "JOB", updated.getId(),
                Map.of("title", updated.getTitle(), "status", updated.getStatus()), null
        );

        return mapToJobPostingDto(updated);
    }

    @Transactional(readOnly = true)
    public PageResponse<JobPostingDto> searchJobs(String status, Long departmentId, String search, Pageable pageable) {
        Page<JobPostingDto> page = jobPostingRepository.searchJobs(status, departmentId, search, pageable)
                .map(this::mapToJobPostingDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public PageResponse<JobPostingDto> getPublicJobs(Pageable pageable) {
        Page<JobPostingDto> page = jobPostingRepository.findByStatusAndDeletedAtIsNull("PUBLISHED", pageable)
                .map(this::mapToJobPostingDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public JobPostingDto getJobById(Long id) {
        JobPosting job = jobPostingRepository.findByIdAndDeletedAtIsNull(id)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + id));
        return mapToJobPostingDto(job);
    }

    // --- Application Operations ---

    @Transactional
    public JobApplicationDto applyForJob(Long jobId, ApplyJobRequest request, UserPrincipal candidateUser) {
        JobPosting job = jobPostingRepository.findByIdAndDeletedAtIsNull(jobId)
                .orElseThrow(() -> new ResourceNotFoundException("Job posting not found: " + jobId));

        if (!"PUBLISHED".equalsIgnoreCase(job.getStatus())) {
            throw new BadRequestException("This job posting is not accepting applications at this time");
        }

        String email = request.getEmail().trim().toLowerCase();

        // 1. Get or Create Candidate Profile
        CandidateProfile candidate = candidateProfileRepository.findByEmail(email)
                .orElseGet(() -> {
                    User linkedUser = null;
                    if (candidateUser != null) {
                        linkedUser = userRepository.findById(candidateUser.getId()).orElse(null);
                    }
                    return candidateProfileRepository.save(CandidateProfile.builder()
                            .user(linkedUser)
                            .firstName(request.getFirstName().trim())
                            .lastName(request.getLastName().trim())
                            .email(email)
                            .phone(request.getPhone())
                            .currentCompany(request.getCurrentCompany())
                            .currentTitle(request.getCurrentTitle())
                            .experienceYears(request.getExperienceYears())
                            .resumeUrl(request.getResumeUrl())
                            .resumeFilename(request.getResumeFilename() != null ? request.getResumeFilename() : "resume.pdf")
                            .skillsSummary(request.getSkillsSummary())
                            .linkedinUrl(request.getLinkedinUrl())
                            .source("CAREER_PORTAL")
                            .build());
                });

        // 2. Prevent duplicate application
        if (jobApplicationRepository.existsByJob_IdAndCandidate_Id(job.getId(), candidate.getId())) {
            throw new BadRequestException("You have already submitted an application for this job opening");
        }

        JobApplication application = JobApplication.builder()
                .job(job)
                .candidate(candidate)
                .status("APPLIED")
                .coverLetter(request.getCoverLetter())
                .resumeUrl(request.getResumeUrl())
                .appliedAt(Instant.now())
                .build();

        JobApplication saved = jobApplicationRepository.save(application);

        Long actorId = candidateUser != null ? candidateUser.getId() : null;
        String actorUsername = candidateUser != null ? candidateUser.getUsername() : candidate.getEmail();
        auditService.logAsync(
                actorId, actorUsername, UserRole.CANDIDATE,
                "JOB_APPLIED", "APPLICATION", saved.getId(),
                Map.of("jobId", job.getId(), "candidateEmail", candidate.getEmail()), null
        );

        return mapToJobApplicationDto(saved);
    }

    @Transactional(readOnly = true)
    public PageResponse<JobApplicationDto> getApplicationsForJob(Long jobId, Pageable pageable) {
        Page<JobApplicationDto> page = jobApplicationRepository.findByJob_IdAndDeletedAtIsNull(jobId, pageable)
                .map(this::mapToJobApplicationDto);
        return PageResponse.from(page);
    }

    @Transactional
    public JobApplicationDto updateApplicationStatus(Long applicationId, String status, String rejectionReason, UserPrincipal actor) {
        if (actor.getRole() != UserRole.ADMIN && actor.getRole() != UserRole.HR) {
            throw new UnauthorizedException("Only HR and Admin can update candidate application stages");
        }

        JobApplication application = jobApplicationRepository.findById(applicationId)
                .orElseThrow(() -> new ResourceNotFoundException("Application not found: " + applicationId));

        String oldStatus = application.getStatus();
        application.setStatus(status.toUpperCase());
        if ("REJECTED".equalsIgnoreCase(status) && rejectionReason != null) {
            application.setRejectionReason(rejectionReason);
        }

        JobApplication updated = jobApplicationRepository.save(application);

        auditService.logAsync(
                actor.getId(), actor.getUsername(), actor.getRole(),
                "APPLICATION_STAGE_CHANGED", "APPLICATION", updated.getId(),
                Map.of("oldStatus", oldStatus, "newStatus", status), null
        );

        return mapToJobApplicationDto(updated);
    }

    private JobPostingDto mapToJobPostingDto(JobPosting job) {
        return JobPostingDto.builder()
                .id(job.getId())
                .title(job.getTitle())
                .departmentId(job.getDepartment().getId())
                .departmentName(job.getDepartment().getName())
                .location(job.getLocation())
                .employmentType(job.getEmploymentType())
                .experienceLevel(job.getExperienceLevel())
                .salaryMin(job.getSalaryMin())
                .salaryMax(job.getSalaryMax())
                .currency(job.getCurrency())
                .description(job.getDescription())
                .requirements(job.getRequirements())
                .status(job.getStatus())
                .postedByName(job.getPostedBy() != null ? job.getPostedBy().getFullName() : null)
                .publishedAt(job.getPublishedAt())
                .closedAt(job.getClosedAt())
                .createdAt(job.getCreatedAt())
                .build();
    }

    private JobApplicationDto mapToJobApplicationDto(JobApplication app) {
        return JobApplicationDto.builder()
                .id(app.getId())
                .jobId(app.getJob().getId())
                .jobTitle(app.getJob().getTitle())
                .departmentName(app.getJob().getDepartment().getName())
                .candidateId(app.getCandidate().getId())
                .candidateName(app.getCandidate().getFullName())
                .candidateEmail(app.getCandidate().getEmail())
                .status(app.getStatus())
                .resumeUrl(app.getResumeUrl())
                .coverLetter(app.getCoverLetter())
                .rejectionReason(app.getRejectionReason())
                .appliedAt(app.getAppliedAt())
                .createdAt(app.getCreatedAt())
                .build();
    }
}
