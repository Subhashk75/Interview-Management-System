-- V6__create_interview_management_tables.sql
-- Create interview rounds, interview sessions, interviewer assignments, and scorecards

CREATE TABLE IF NOT EXISTS interview_rounds (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    job_id BIGINT NOT NULL,
    round_order INT NOT NULL,
    name VARCHAR(100) NOT NULL,
    type VARCHAR(30) NOT NULL DEFAULT 'ONLINE' COMMENT 'ONLINE, OFFLINE',
    description TEXT NULL,
    duration_minutes INT NOT NULL DEFAULT 60,
    passing_score DECIMAL(3,2) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_round_job FOREIGN KEY (job_id) REFERENCES job_postings (id) ON DELETE CASCADE,
    CONSTRAINT uk_job_round_order UNIQUE (job_id, round_order)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS interviews (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    application_id BIGINT NOT NULL,
    round_id BIGINT NOT NULL,
    scheduled_start_time DATETIME NOT NULL,
    scheduled_end_time DATETIME NOT NULL,
    interview_type VARCHAR(30) NOT NULL DEFAULT 'ONLINE' COMMENT 'ONLINE, OFFLINE',
    meeting_link VARCHAR(500) NULL,
    location VARCHAR(255) NULL,
    status VARCHAR(30) NOT NULL DEFAULT 'SCHEDULED' COMMENT 'SCHEDULED, CONFIRMED, COMPLETED, CANCELLED, RESCHEDULED, NO_SHOW',
    cancellation_reason TEXT NULL,
    rescheduled_from_id BIGINT NULL,
    created_by BIGINT NOT NULL,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_interview_application FOREIGN KEY (application_id) REFERENCES job_applications (id) ON DELETE RESTRICT,
    CONSTRAINT fk_interview_round FOREIGN KEY (round_id) REFERENCES interview_rounds (id) ON DELETE RESTRICT,
    CONSTRAINT fk_interview_rescheduled_from FOREIGN KEY (rescheduled_from_id) REFERENCES interviews (id) ON DELETE SET NULL,
    CONSTRAINT fk_interview_created_by FOREIGN KEY (created_by) REFERENCES users (id) ON DELETE RESTRICT
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS interview_assignments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_id BIGINT NOT NULL,
    is_lead BOOLEAN NOT NULL DEFAULT FALSE,
    status VARCHAR(30) NOT NULL DEFAULT 'ASSIGNED' COMMENT 'ASSIGNED, ACCEPTED, DECLINED',
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_assignment_interview FOREIGN KEY (interview_id) REFERENCES interviews (id) ON DELETE CASCADE,
    CONSTRAINT fk_assignment_interviewer FOREIGN KEY (interviewer_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_interview_interviewer UNIQUE (interview_id, interviewer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS interview_feedback (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    interview_id BIGINT NOT NULL,
    interviewer_id BIGINT NOT NULL,
    technical_rating DECIMAL(3,2) NOT NULL,
    communication_rating DECIMAL(3,2) NOT NULL,
    problem_solving_rating DECIMAL(3,2) NOT NULL,
    cultural_fit_rating DECIMAL(3,2) NOT NULL,
    overall_rating DECIMAL(3,2) NOT NULL,
    recommendation VARCHAR(30) NOT NULL COMMENT 'STRONG_HIRE, HIRE, NEUTRAL, DO_NOT_HIRE, STRONG_DO_NOT_HIRE',
    strengths TEXT NULL,
    weaknesses TEXT NULL,
    detailed_notes TEXT NOT NULL,
    submitted_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    is_submitted BOOLEAN NOT NULL DEFAULT TRUE,
    version BIGINT NOT NULL DEFAULT 0,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP,
    CONSTRAINT fk_feedback_interview FOREIGN KEY (interview_id) REFERENCES interviews (id) ON DELETE CASCADE,
    CONSTRAINT fk_feedback_interviewer FOREIGN KEY (interviewer_id) REFERENCES users (id) ON DELETE RESTRICT,
    CONSTRAINT uk_feedback_interview_interviewer UNIQUE (interview_id, interviewer_id)
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;
