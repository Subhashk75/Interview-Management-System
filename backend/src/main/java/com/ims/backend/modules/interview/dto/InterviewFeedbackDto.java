package com.ims.backend.modules.interview.dto;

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
public class InterviewFeedbackDto {
    private Long id;
    private Long interviewId;
    private Long interviewerId;
    private String interviewerName;
    private BigDecimal technicalRating;
    private BigDecimal communicationRating;
    private BigDecimal problemSolvingRating;
    private BigDecimal culturalFitRating;
    private BigDecimal overallRating;
    private String recommendation;
    private String strengths;
    private String weaknesses;
    private String detailedNotes;
    private Instant submittedAt;
}
