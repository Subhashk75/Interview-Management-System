package com.ims.backend.modules.interview.dto;

import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.Instant;
import java.time.LocalDateTime;
import java.util.List;

@Data
@Builder
@NoArgsConstructor
@AllArgsConstructor
public class InterviewDto {
    private Long id;
    private Long applicationId;
    private String candidateName;
    private String candidateEmail;
    private String jobTitle;
    private Long roundId;
    private String roundName;
    private Integer roundOrder;
    private LocalDateTime scheduledStartTime;
    private LocalDateTime scheduledEndTime;
    private String interviewType;
    private String meetingLink;
    private String location;
    private String status;
    private String cancellationReason;
    private Long rescheduledFromId;
    private List<InterviewerAssignmentDto> interviewers;
    private List<InterviewFeedbackDto> feedbacks;
    private Instant createdAt;

    @Data
    @Builder
    @NoArgsConstructor
    @AllArgsConstructor
    public static class InterviewerAssignmentDto {
        private Long interviewerId;
        private String interviewerName;
        private String interviewerEmail;
        private boolean isLead;
        private String status;
    }
}
