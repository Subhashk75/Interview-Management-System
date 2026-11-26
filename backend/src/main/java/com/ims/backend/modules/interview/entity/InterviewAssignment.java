package com.ims.backend.modules.interview.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.users.entity.User;
import jakarta.persistence.*;
import lombok.*;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "interview_assignments",
    indexes = {
        @Index(name = "idx_interviewer_assignments", columnList = "interviewer_id, status")
    },
    uniqueConstraints = {
        @UniqueConstraint(name = "uk_interview_interviewer", columnNames = {"interview_id", "interviewer_id"})
    }
)
public class InterviewAssignment extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interview_id", nullable = false)
    private Interview interview;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "interviewer_id", nullable = false)
    private User interviewer;

    @Builder.Default
    @Column(name = "is_lead", nullable = false)
    private boolean isLead = false;

    @Builder.Default
    @Column(name = "status", nullable = false, length = 30)
    private String status = "ASSIGNED"; // ASSIGNED, ACCEPTED, DECLINED
}
