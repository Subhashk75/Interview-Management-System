package com.ims.backend.modules.interview.dto;

import io.swagger.v3.oas.annotations.media.Schema;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class ScheduleInterviewRequest {

    @NotNull(message = "Job Application ID is required")
    @Schema(example = "1")
    private Long applicationId;

    @NotNull(message = "Interview Round ID is required")
    @Schema(example = "1")
    private Long roundId;

    @NotNull(message = "Scheduled start time is required")
    @Schema(example = "2026-03-02T10:00:00")
    private LocalDateTime scheduledStartTime;

    @NotNull(message = "Scheduled end time is required")
    @Schema(example = "2026-03-02T11:00:00")
    private LocalDateTime scheduledEndTime;

    @Builder.Default
    @Schema(example = "ONLINE")
    private String interviewType = "ONLINE"; // ONLINE, OFFLINE

    @Schema(example = "https://meet.google.com/abc-defg-hij")
    private String meetingLink;

    @Schema(example = "Conference Room 4A / Virtual")
    private String location;

    @NotEmpty(message = "At least one interviewer ID must be assigned")
    @Schema(example = "[3]")
    private List<Long> interviewerIds;

    @Schema(example = "3")
    private Long leadInterviewerId;
}
