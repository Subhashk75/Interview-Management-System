package com.ims.backend.modules.recruitment.entity;

import com.ims.backend.common.BaseEntity;
import jakarta.persistence.*;
import lombok.*;

import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "job_applications",
    indexes = {
        @Index(name = "idx_applications_job_status", columnList = "job_id, status"),
        @Index(name = "idx_applications_candidate", columnList = "candidate_id")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_job_candidate", columnNames = {"job_id", "candidate_id"})
    }
)
public class JobApplication extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting job;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "candidate_id", nullable = false)
    private CandidateProfile candidate;

    @Builder.Default
    @Column(name = "status", nullable = false, length = 30)
    private String status = "APPLIED"; // APPLIED, SCREENING, INTERVIEWING, OFFERED, HIRED, REJECTED, WITHDRAWN

    @Column(name = "cover_letter", columnDefinition = "TEXT")
    private String coverLetter;

    @Column(name = "resume_url", length = 500)
    private String resumeUrl;

    @Column(name = "rejection_reason", columnDefinition = "TEXT")
    private String rejectionReason;

    @Builder.Default
    @Column(name = "applied_at", nullable = false)
    private Instant appliedAt = Instant.now();

    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Long version = 0L;

    @Column(name = "deleted_at")
    private Instant deletedAt;
}
