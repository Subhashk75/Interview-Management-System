package com.ims.backend.modules.interview.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.recruitment.entity.JobPosting;
import jakarta.persistence.*;
import lombok.*;

import java.math.BigDecimal;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "interview_rounds",
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_job_round_order", columnNames = {"job_id", "round_order"})
    }
)
public class InterviewRound extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "job_id", nullable = false)
    private JobPosting job;

    @Column(name = "round_order", nullable = false)
    private Integer roundOrder;

    @Column(name = "name", nullable = false, length = 100)
    private String name;

    @Builder.Default
    @Column(name = "type", nullable = false, length = 30)
    private String type = "ONLINE"; // ONLINE, OFFLINE

    @Column(name = "description", columnDefinition = "TEXT")
    private String description;

    @Builder.Default
    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes = 60;

    @Column(name = "passing_score", precision = 3, scale = 2)
    private BigDecimal passingScore;
}
