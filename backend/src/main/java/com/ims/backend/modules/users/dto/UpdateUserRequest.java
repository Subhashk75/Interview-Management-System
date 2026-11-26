package com.ims.backend.modules.users.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDate;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateUserRequest {

    @NotBlank(message = "Full name is required")
    @Schema(example = "Alexandra Smith")
    private String fullName;

    @Schema(example = "1")
    private Long departmentId;

    @Schema(example = "Staff Engineer")
    private String designation;

    @Schema(example = "FULL_TIME")
    private String employmentType;

    @Schema(example = "+1-555-0199")
    private String phone;

    @Schema(example = "2026-02-01")
    private LocalDate joiningDate;
}
