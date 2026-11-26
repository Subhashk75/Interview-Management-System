package com.ims.backend.modules.leave.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveApprovalDto {
    private Long id;
    private Long approverId;
    private String approverName;
    private String status;
    private String remarks;
    private Integer stepNumber;
    private Instant actionTimestamp;
}
