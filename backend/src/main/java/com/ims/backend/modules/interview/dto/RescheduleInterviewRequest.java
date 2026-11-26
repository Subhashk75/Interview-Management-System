package com.ims.backend.modules.interview.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class RescheduleInterviewRequest {

    @NotNull(message = "New scheduled start time is required")
    @Schema(example = "2026-03-03T14:00:00")
    private LocalDateTime newStartTime;

    @NotNull(message = "New scheduled end time is required")
    @Schema(example = "2026-03-03T15:00:00")
    private LocalDateTime newEndTime;

    @NotBlank(message = "Reschedule reason is required")
    @Schema(example = "Interviewer emergency production incident")
    private String reason;

    @Schema(example = "https://meet.google.com/xyz-uvw-rst")
    private String newMeetingLink;
}
