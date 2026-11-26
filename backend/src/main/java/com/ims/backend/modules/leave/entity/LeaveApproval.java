package com.ims.backend.modules.leave.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.modules.users.entity.User;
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
    name = "leave_approvals",
    indexes = {
        @Index(name = "idx_leave_approvals_app", columnList = "leave_application_id"),
        @Index(name = "idx_leave_approvals_approver", columnList = "approver_id")
    }
)
public class LeaveApproval extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "leave_application_id", nullable = false)
    private LeaveApplication leaveApplication;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approver_id", nullable = false)
    private User approver;

    @Column(name = "status", nullable = false, length = 30)
    private String status; // APPROVED, REJECTED

    @Column(name = "remarks", columnDefinition = "TEXT")
    private String remarks;

    @Builder.Default
    @Column(name = "step_number", nullable = false)
    private Integer stepNumber = 1;

    @Builder.Default
    @Column(name = "action_timestamp", nullable = false)
    private Instant actionTimestamp = Instant.now();
}
