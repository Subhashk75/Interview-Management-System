package com.ims.backend.modules.recruitment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class CreateJobRequest {

    @NotBlank(message = "Job title is required")
    @Schema(example = "Senior Backend Engineer (Java)")
    private String title;

    @NotNull(message = "Department ID is required")
    @Schema(example = "1")
    private Long departmentId;

    @NotBlank(message = "Location is required")
    @Schema(example = "San Francisco, CA (Hybrid)")
    private String location;

    @Builder.Default
    @Schema(example = "FULL_TIME")
    private String employmentType = "FULL_TIME";

    @NotBlank(message = "Experience level is required")
    @Schema(example = "SENIOR")
    private String experienceLevel;

    @Schema(example = "140000.00")
    private BigDecimal salaryMin;

    @Schema(example = "180000.00")
    private BigDecimal salaryMax;

    @Builder.Default
    @Schema(example = "USD")
    private String currency = "USD";

    @NotBlank(message = "Job description is required")
    @Schema(example = "We are seeking a seasoned Java backend engineer to lead our distributed platform...")
    private String description;

    @NotBlank(message = "Job requirements are required")
    @Schema(example = "5+ years of Java, Spring Boot, MySQL, high-concurrency systems design...")
    private String requirements;
}
