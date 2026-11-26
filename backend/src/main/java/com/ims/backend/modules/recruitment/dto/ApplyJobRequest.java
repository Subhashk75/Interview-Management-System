package com.ims.backend.modules.recruitment.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.Email;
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
public class ApplyJobRequest {

    @NotBlank(message = "First name is required")
    @Schema(example = "Michael")
    private String firstName;

    @NotBlank(message = "Last name is required")
    @Schema(example = "Chang")
    private String lastName;

    @NotBlank(message = "Email is required")
    @Email(message = "Must be a valid email format")
    @Schema(example = "michael.chang@example.com")
    private String email;

    @Schema(example = "+1-555-0177")
    private String phone;

    @Schema(example = "Stripe")
    private String currentCompany;

    @Schema(example = "Senior Software Engineer")
    private String currentTitle;

    @Schema(example = "6.5")
    private BigDecimal experienceYears;

    @NotBlank(message = "Resume URL is required")
    @Schema(example = "https://ims-storage.internal/resumes/m_chang.pdf")
    private String resumeUrl;

    @Schema(example = "m_chang_resume.pdf")
    private String resumeFilename;

    @Schema(example = "Java, Spring Boot, Microservices, MySQL, Distributed Systems")
    private String skillsSummary;

    @Schema(example = "https://linkedin.com/in/michaelchang")
    private String linkedinUrl;

    @Schema(example = "I am excited to apply for the Senior Backend Engineer role...")
    private String coverLetter;
}
