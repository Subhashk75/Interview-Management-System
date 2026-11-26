package com.ims.backend.modules.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewRoundDto {
    private Long id;
    private Long jobId;
    private Integer roundOrder;
    private String name;
    private String type;
    private String description;
    private Integer durationMinutes;
    private BigDecimal passingScore;
}
