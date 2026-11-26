package com.ims.backend.modules.interview.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.users.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;
import java.time.Instant;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "interview_feedback",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_feedback_interview_interviewer", columnNames = {"interview_id", "interviewer_id"})
    }
)
public class InterviewFeedback extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Column(name = "technical_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal technicalRating;

    @Column(name = "communication_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal communicationRating;

    @Column(name = "problem_solving_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal problemSolvingRating;

    @Column(name = "cultural_fit_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal culturalFitRating;

    @Column(name = "overall_rating", nullable = false, precision = 3, scale = 2)
    private BigDecimal overallRating;

    @Column(name = "recommendation", nullable = false, length = 30)
    private String recommendation; // STRONG_HIRE, HIRE, NEUTRAL, DO_NOT_HIRE, STRONG_DO_NOT_HIRE

    @Column(name = "strengths", columnDefinition = "TEXT")
    private String strengths;

    @Column(name = "weaknesses", columnDefinition = "TEXT")
    private String weaknesses;

    @Column(name = "detailed_notes", nullable = false, columnDefinition = "TEXT")
    private String detailedNotes;

    @Builder.Default
    @Column(name = "submitted_at", nullable = false)
    private Instant submittedAt = Instant.now();

    @Builder.Default
    @Column(name = "is_submitted", nullable = false)
    private boolean isSubmitted = true;

    @Version
    @Builder.Default
    @Column(name = "version", nullable = false)
    private Long version = 0L;
}
