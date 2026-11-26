# Enterprise Interview Management System (IMS)
## Database Architecture & Data Modeling Specification (MySQL 8.0 / InnoDB)

**Document:** `docs/database-design.md`  
**Status:** Approved & Production Implemented  
**Engine:** MySQL 8.0 (InnoDB, utf8mb4)  
**Migration Tool:** Flyway (V1..V8)  
**ORM:** Spring Data JPA / Hibernate 6  
**Security:** Spring Security + JWT  

---

### 1. Database Architectural Principles & Schema Normalization

The system adopts a strictly normalized 3NF relational design modeled after enterprise ATS/HRMS benchmarks (Greenhouse, Lever, BambooHR).

1. **Primary Keys:** `BIGINT AUTO_INCREMENT` for all tables.
2. **Referential Integrity:** Explicit Foreign Key constraints with appropriate `ON DELETE RESTRICT`, `CASCADE`, or `SET NULL` actions.
3. **Data Types:**
   - Financial compensation and ratings: `DECIMAL(12,2)` and `DECIMAL(3,2)`.
   - Dates & Schedules: `DATE` for calendar dates, `TIME` for working hours, `DATETIME` for timestamps.
   - Credentials: BCrypt hashes in `VARCHAR(255)`.
4. **Optimistic Locking:** `@Version Long version` on concurrent business aggregates (`interviews`, `job_postings`, `job_applications`, `leave_applications`, `users`).
5. **Soft Deletion:** `deleted_at DATETIME NULL` on core entities requiring retention (`users`, `job_postings`, `job_applications`).
6. **Double-Booking & Conflict Protections:**
   - Multi-column unique indexes (`job_id, candidate_id` to block duplicate applications; `interview_id, interviewer_id` to block duplicate feedback/assignments).
   - Database queries validating interviewer free/busy slots against existing interviews, approved leave, configured working hours, and applicable company holidays.

---

### 2. Table Catalog & Domain Grouping

#### Group 1: User Management & Governance
1. `roles` (Lookup: `ADMIN`, `HR`, `INTERVIEWER`, `MANAGER`, `CANDIDATE`)
2. `departments` (Organizational hierarchy & location units)
3. `users` (Central employee and candidate accounts)
4. `user_approvals` (Admin governance trail for account activation)
5. `working_schedules` (Weekly working days 1..7 and operating hours per employee)
6. `user_sessions` (Refresh token rotation hashes, device IP, user agent, expiration)

#### Group 2: Holiday & Leave Management
7. `holidays` (Company holidays with recurring and global scope)
8. `holiday_departments` (Department-specific holiday applicability join table)
9. `leave_applications` (Time-off requests with working-day calculations)
10. `leave_approvals` (Multi-tier decision trail with approver remarks)

#### Group 3: Recruitment & Job Management
11. `job_postings` (Job requisitions with salary ranges and publication statuses)
12. `candidate_profiles` (Persistent candidate contact information and resume storage)
13. `job_applications` (Application instances linking candidate to job with stage tracking)

#### Group 4: Interview Management
14. `interview_rounds` (Sequenced stages per job opening with duration and passing score)
15. `interviews` (Scheduled interview session with link/location and reschedule history)
16. `interview_assignments` (Panel interviewer mapping with lead interviewer designation)
17. `interview_feedback` (Blind structured evaluation scorecards with 5-axis decimal ratings)

#### Group 5: Supporting Infrastructure
18. `notifications` (In-app alerts for schedules, approvals, and decisions)
19. `audit_logs` (Immutable compliance log of all state mutations)

---

### 3. Flyway Migration Inventory

All migration scripts reside in [backend/src/main/resources/db/migration/](file:///e:/My%20Project/Interview%20Management%20System/backend/src/main/resources/db/migration/):
- `V1__create_roles_and_departments.sql`: Roles & departments master tables and seed data.
- `V2__create_users_and_approvals.sql`: Users table, admin approval table, and initial admin account seed.
- `V3__create_working_schedules.sql`: Weekly working schedules and user session management.
- `V4__create_holidays_and_leave_tables.sql`: Holidays, department mapping, leave applications, and approval history.
- `V5__create_job_management_tables.sql`: Job postings, candidate profiles, and job applications.
- `V6__create_interview_management_tables.sql`: Interview rounds, interview instances, panel assignments, and feedback scorecards.
- `V7__create_notifications_and_audit_logs.sql`: Notifications and compliance audit logs.
- `V8__create_indexes_and_constraints.sql`: Composite search indexes, filtering indexes, and performance optimizations.
