package com.ims.backend.modules.recruitment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class UpdateJobRequest {

    @NotBlank(message = "Job title is required")
    @Schema(example = "Staff Backend Engineer")
    private String title;

    @Schema(example = "1")
    private Long departmentId;

    @Schema(example = "Remote (US)")
    private String location;

    @Schema(example = "FULL_TIME")
    private String employmentType;

    @Schema(example = "LEAD")
    private String experienceLevel;

    @Schema(example = "160000.00")
    private BigDecimal salaryMin;

    @Schema(example = "210000.00")
    private BigDecimal salaryMax;

    @Schema(example = "USD")
    private String currency;

    @Schema(example = "Updated job description...")
    private String description;

    @Schema(example = "Updated requirements...")
    private String requirements;

    @Schema(description = "Job Status: DRAFT, PUBLISHED, CLOSED, ON_HOLD", example = "PUBLISHED")
    private String status;
}
