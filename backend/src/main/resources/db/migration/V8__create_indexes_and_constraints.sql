-- V8__create_indexes_and_constraints.sql
-- Create composite search indexes, filtering indexes, and performance optimizations

-- User & Organization Indexes
CREATE INDEX idx_users_role_status ON users (role_id, status);
CREATE INDEX idx_users_department ON users (department_id);
CREATE INDEX idx_users_deleted ON users (deleted_at);
CREATE INDEX idx_user_approvals_user ON user_approvals (user_id);
CREATE INDEX idx_user_approvals_status ON user_approvals (status);
CREATE INDEX idx_user_sessions_user_revoked ON user_sessions (user_id, is_revoked);
CREATE INDEX idx_user_sessions_expires ON user_sessions (expires_at);

-- Holiday & Leave Indexes
CREATE INDEX idx_holidays_date ON holidays (holiday_date);
CREATE INDEX idx_leave_user_dates ON leave_applications (user_id, start_date, end_date);
CREATE INDEX idx_leave_status ON leave_applications (status);
CREATE INDEX idx_leave_approvals_app ON leave_approvals (leave_application_id);
CREATE INDEX idx_leave_approvals_approver ON leave_approvals (approver_id);

-- Recruitment & Job Indexes
CREATE INDEX idx_jobs_dept_status ON job_postings (department_id, status);
CREATE INDEX idx_jobs_status ON job_postings (status);
CREATE INDEX idx_jobs_deleted ON job_postings (deleted_at);
CREATE INDEX idx_candidates_email ON candidate_profiles (email);
CREATE INDEX idx_candidates_name ON candidate_profiles (last_name, first_name);
CREATE INDEX idx_applications_job_status ON job_applications (job_id, status);
CREATE INDEX idx_applications_candidate ON job_applications (candidate_id);

-- Interview Management Indexes
CREATE INDEX idx_interviews_app ON interviews (application_id);
CREATE INDEX idx_interviews_timeline ON interviews (scheduled_start_time, scheduled_end_time);
CREATE INDEX idx_interviews_status ON interviews (status);
CREATE INDEX idx_interviewer_assignments ON interview_assignments (interviewer_id, status);

-- Notifications & Audit Indexes
CREATE INDEX idx_notifications_user_read ON notifications (recipient_id, is_read);
CREATE INDEX idx_audit_entity ON audit_logs (entity_type, entity_id);
CREATE INDEX idx_audit_actor ON audit_logs (actor_id, created_at);
