package com.ims.backend.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobPostingDto {
    private Long id;
    private String title;
    private Long departmentId;
    private String departmentName;
    private String location;
    private String employmentType;
    private String experienceLevel;
    private BigDecimal salaryMin;
    private BigDecimal salaryMax;
    private String currency;
    private String description;
    private String requirements;
    private String status;
    private String postedByName;
    private Instant publishedAt;
    private Instant closedAt;
    private Instant createdAt;
}
