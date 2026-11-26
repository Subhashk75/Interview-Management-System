package com.ims.backend.modules.leave.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class LeaveApplicationRequest {

    @NotBlank(message = "Leave type is required")
    @Schema(example = "CASUAL")
    private String leaveType; // CASUAL, SICK, ANNUAL, MATERNITY, PATERNITY, UNPAID

    @NotNull(message = "Start date is required")
    @Schema(example = "2026-03-10")
    private LocalDate startDate;

    @NotNull(message = "End date is required")
    @Schema(example = "2026-03-12")
    private LocalDate endDate;

    @NotBlank(message = "Reason is required")
    @Schema(example = "Personal family commitment")
    private String reason;
}
