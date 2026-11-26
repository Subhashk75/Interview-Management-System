package com.ims.backend.modules.interview.dto;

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
public class CreateInterviewRoundRequest {

    @NotNull(message = "Round order is required")
    @Schema(example = "1")
    private Integer roundOrder;

    @NotBlank(message = "Round name is required")
    @Schema(example = "Technical Architecture & System Design")
    private String name;

    @Builder.Default
    @Schema(example = "ONLINE")
    private String type = "ONLINE"; // ONLINE, OFFLINE

    @Schema(example = "Evaluate distributed systems, caching, concurrency, and DB design")
    private String description;

    @Builder.Default
    @Schema(example = "60")
    private Integer durationMinutes = 60;

    @Schema(example = "3.50")
    private BigDecimal passingScore;
}
