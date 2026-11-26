package com.ims.backend.modules.recruitment.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class JobApplicationDto {
    private Long id;
    private Long jobId;
    private String jobTitle;
    private String departmentName;
    private Long candidateId;
    private String candidateName;
    private String candidateEmail;
    private String status;
    private String resumeUrl;
    private String coverLetter;
    private String rejectionReason;
    private Instant appliedAt;
    private Instant createdAt;
}
