-- V1__create_roles_and_departments.sql
-- Create roles and departments lookup tables

CREATE TABLE IF NOT EXISTS roles (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(50) NOT NULL UNIQUE,
    description VARCHAR(255) NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

CREATE TABLE IF NOT EXISTS departments (
    id BIGINT AUTO_INCREMENT PRIMARY KEY,
    name VARCHAR(100) NOT NULL UNIQUE,
    code VARCHAR(50) NOT NULL UNIQUE,
    description TEXT NULL,
    head_user_id BIGINT NULL,
    created_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP,
    updated_at DATETIME NOT NULL DEFAULT CURRENT_TIMESTAMP ON UPDATE CURRENT_TIMESTAMP
) ENGINE=InnoDB DEFAULT CHARSET=utf8mb4 COLLATE=utf8mb4_unicode_ci;

-- Initial Seed Data for Roles
INSERT INTO roles (name, description) VALUES
('ADMIN', 'System Administrator with full access to accounts and configurations'),
('HR', 'Human Resources Manager and Recruitment Coordinator'),
('INTERVIEWER', 'Technical or Domain Interviewer evaluating candidates'),
('MANAGER', 'Hiring Manager overseeing department requisitions and team leave'),
('CANDIDATE', 'External or registered applicant applying for positions');

-- Seed Standard Departments
INSERT INTO departments (name, code, description) VALUES
('Engineering', 'ENG', 'Software Engineering, Infrastructure and Architecture'),
('Talent Acquisition', 'TA', 'Human Resources, Sourcing and Recruitment'),
('Product Management', 'PM', 'Product Strategy, UX and Design'),
('Operations', 'OPS', 'IT Systems, Compliance and Business Operations');
