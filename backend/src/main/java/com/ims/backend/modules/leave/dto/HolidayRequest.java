package com.ims.backend.modules.leave.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;
import java.util.Set;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class HolidayRequest {

    @NotBlank(message = "Holiday name is required")
    @Schema(example = "New Year's Day")
    private String name;

    @NotNull(message = "Holiday date is required")
    @Schema(example = "2026-01-01")
    private LocalDate holidayDate;

    @Builder.Default
    @Schema(example = "false")
    private boolean isRecurring = false;

    @Builder.Default
    @Schema(example = "true")
    private boolean appliesToAll = true;

    @Schema(description = "Department IDs if appliesToAll is false", example = "[1, 2]")
    private Set<Long> departmentIds;
}
