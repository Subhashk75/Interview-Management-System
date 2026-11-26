package com.ims.backend.modules.interview.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.DecimalMax;
import jakarta.validation.constraints.DecimalMin;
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
public class SubmitFeedbackRequest {

    @NotNull(message = "Technical rating is required (0.00 to 5.00)")
    @DecimalMin("0.00") @DecimalMax("5.00")
    @Schema(example = "4.50")
    private BigDecimal technicalRating;

    @NotNull(message = "Communication rating is required (0.00 to 5.00)")
    @DecimalMin("0.00") @DecimalMax("5.00")
    @Schema(example = "4.00")
    private BigDecimal communicationRating;

    @NotNull(message = "Problem solving rating is required (0.00 to 5.00)")
    @DecimalMin("0.00") @DecimalMax("5.00")
    @Schema(example = "4.25")
    private BigDecimal problemSolvingRating;

    @NotNull(message = "Cultural fit rating is required (0.00 to 5.00)")
    @DecimalMin("0.00") @DecimalMax("5.00")
    @Schema(example = "4.50")
    private BigDecimal culturalFitRating;

    @NotNull(message = "Overall rating is required (0.00 to 5.00)")
    @DecimalMin("0.00") @DecimalMax("5.00")
    @Schema(example = "4.30")
    private BigDecimal overallRating;

    @NotBlank(message = "Recommendation is required (STRONG_HIRE, HIRE, NEUTRAL, DO_NOT_HIRE, STRONG_DO_NOT_HIRE)")
    @Schema(example = "STRONG_HIRE")
    private String recommendation;

    @Schema(example = "Demonstrated deep mastery of Spring Boot, distributed transaction semantics, and MySQL query indexing.")
    private String strengths;

    @Schema(example = "Could improve familiarity with Kafka dead-letter queue strategies.")
    private String weaknesses;

    @NotBlank(message = "Detailed notes are required")
    @Schema(example = "Exceeded bar for Staff backend engineer. Recommended for next round with leadership.")
    private String detailedNotes;
}
