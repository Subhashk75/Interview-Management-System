package com.ims.backend.modules.leave.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveApprovalRequest {

    @NotNull(message = "Approval decision is required")
    @Schema(example = "true")
    private Boolean approve; // true = APPROVED, false = REJECTED

    @Schema(example = "Approved. Work coverage confirmed.")
    private String remarks;
}
