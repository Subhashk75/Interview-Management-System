package com.ims.backend.modules.interview;

import com.ims.backend.exception.BadRequestException;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.interview.dto.CreateInterviewRoundRequest;
import com.ims.backend.modules.interview.dto.InterviewDto;
import com.ims.backend.modules.interview.dto.InterviewRoundDto;
import com.ims.backend.modules.interview.dto.ScheduleInterviewRequest;
import com.ims.backend.modules.interview.service.InterviewService;
import com.ims.backend.modules.leave.dto.HolidayRequest;
import com.ims.backend.modules.leave.dto.LeaveApplicationDto;
import com.ims.backend.modules.leave.dto.LeaveApplicationRequest;
import com.ims.backend.modules.leave.service.LeaveService;
import com.ims.backend.modules.recruitment.dto.ApplyJobRequest;
import com.ims.backend.modules.recruitment.dto.CreateJobRequest;
import com.ims.backend.modules.recruitment.dto.JobApplicationDto;
import com.ims.backend.modules.recruitment.dto.JobPostingDto;
import com.ims.backend.modules.recruitment.service.JobService;
import com.ims.backend.modules.users.entity.*;
import com.ims.backend.modules.users.repository.DepartmentRepository;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import com.ims.backend.modules.users.repository.WorkingScheduleRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

@SpringBootTest
class InterviewWorkflowTest {

    @Autowired
    private JobService jobService;

    @Autowired
    private LeaveService leaveService;

    @Autowired
    private InterviewService interviewService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private DepartmentRepository departmentRepository;

    @Autowired
    private WorkingScheduleRepository workingScheduleRepository;

    private User admin;
    private User hr;
    private User interviewer;
    private User candidateUser;
    private Department engineering;
    private JobPostingDto job;
    private InterviewRoundDto round;
    private JobApplicationDto application;

    @BeforeEach
    void setUp() {
        Role adminRole = roleRepository.findByName(UserRole.ADMIN).orElseGet(() ->
                roleRepository.save(Role.builder().name(UserRole.ADMIN).description("Admin").build()));
        Role hrRole = roleRepository.findByName(UserRole.HR).orElseGet(() ->
                roleRepository.save(Role.builder().name(UserRole.HR).description("HR").build()));
        Role interviewerRole = roleRepository.findByName(UserRole.INTERVIEWER).orElseGet(() ->
                roleRepository.save(Role.builder().name(UserRole.INTERVIEWER).description("Interviewer").build()));
        Role candidateRole = roleRepository.findByName(UserRole.CANDIDATE).orElseGet(() ->
                roleRepository.save(Role.builder().name(UserRole.CANDIDATE).description("Candidate").build()));

        engineering = departmentRepository.findByCode("ENG_TEST").orElseGet(() ->
                departmentRepository.save(Department.builder().name("Engineering Test").code("ENG_TEST").build()));

        admin = userRepository.findByEmail("admin.test@ims.internal").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("admin_test")
                        .fullName("Admin Test")
                        .email("admin.test@ims.internal")
                        .passwordHash("$2a$12$hash")
                        .role(adminRole)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .build()));

        hr = userRepository.findByEmail("hr.test@ims.internal").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("hr_test")
                        .fullName("HR Test")
                        .email("hr.test@ims.internal")
                        .passwordHash("$2a$12$hash")
                        .role(hrRole)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .build()));

        interviewer = userRepository.findByEmail("interviewer.test@ims.internal").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("interviewer_test")
                        .fullName("Interviewer Test")
                        .email("interviewer.test@ims.internal")
                        .passwordHash("$2a$12$hash")
                        .role(interviewerRole)
                        .department(engineering)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .build()));

        candidateUser = userRepository.findByEmail("cand.test@ims.internal").orElseGet(() ->
                userRepository.save(User.builder()
                        .username("cand_test")
                        .fullName("Candidate Test")
                        .email("cand.test@ims.internal")
                        .passwordHash("$2a$12$hash")
                        .role(candidateRole)
                        .status(UserStatus.ACTIVE)
                        .mustChangePassword(false)
                        .build()));

        // Setup working schedules (Mon-Fri 09:00-18:00)
        for (int day = 1; day <= 5; day++) {
            if (workingScheduleRepository.findByUser_IdAndDayOfWeek(interviewer.getId(), day).isEmpty()) {
                workingScheduleRepository.save(WorkingSchedule.builder()
                        .user(interviewer)
                        .dayOfWeek(day)
                        .startTime(LocalTime.of(9, 0))
                        .endTime(LocalTime.of(18, 0))
                        .isWorkingDay(true)
                        .timezone("UTC")
                        .build());
            }
        }

        // Create and publish a job
        job = jobService.createJob(CreateJobRequest.builder()
                .title("Full Stack Architect")
                .departmentId(engineering.getId())
                .location("San Francisco, CA")
                .experienceLevel("LEAD")
                .description("Build enterprise systems")
                .requirements("Java, Spring, MySQL")
                .build(), new UserPrincipal(hr));

        jobService.updateJob(job.getId(), com.ims.backend.modules.recruitment.dto.UpdateJobRequest.builder()
                .title(job.getTitle())
                .status("PUBLISHED")
                .build(), new UserPrincipal(hr));

        // Create Round
        round = interviewService.createRound(job.getId(), CreateInterviewRoundRequest.builder()
                .roundOrder(1)
                .name("Technical Architecture")
                .type("ONLINE")
                .durationMinutes(60)
                .passingScore(BigDecimal.valueOf(3.50))
                .build(), new UserPrincipal(hr));

        // Candidate applies
        application = jobService.applyForJob(job.getId(), ApplyJobRequest.builder()
                .firstName("Candidate")
                .lastName("Test")
                .email("cand.test@ims.internal")
                .resumeUrl("https://storage/resume.pdf")
                .build(), new UserPrincipal(candidateUser));
    }

    @Test
    @DisplayName("Duplicate job applications should be rejected with BadRequestException")
    void testDuplicateJobApplication_Rejected() {
        assertThatThrownBy(() -> jobService.applyForJob(job.getId(), ApplyJobRequest.builder()
                .firstName("Candidate")
                .lastName("Test")
                .email("cand.test@ims.internal")
                .resumeUrl("https://storage/resume.pdf")
                .build(), new UserPrincipal(candidateUser)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already submitted an application");
    }

    @Test
    @DisplayName("Scheduling interview outside working hours should be rejected")
    void testScheduleInterview_OutsideWorkingHours_Rejected() {
        // Schedule at 20:00 (outside 09:00-18:00)
        LocalDateTime start = LocalDate.now().plusDays(7).atTime(20, 0);
        LocalDateTime end = start.plusHours(1);

        assertThatThrownBy(() -> interviewService.scheduleInterview(ScheduleInterviewRequest.builder()
                .applicationId(application.getId())
                .roundId(round.getId())
                .scheduledStartTime(start)
                .scheduledEndTime(end)
                .interviewerIds(List.of(interviewer.getId()))
                .build(), new UserPrincipal(hr)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("outside working hours");
    }

    @Test
    @DisplayName("Scheduling interview on company holiday should be rejected")
    void testScheduleInterview_OnCompanyHoliday_Rejected() {
        // Make next Monday a holiday
        LocalDate nextMonday = LocalDate.now().plusDays((8 - LocalDate.now().getDayOfWeek().getValue()) % 7);
        if (nextMonday.isEqual(LocalDate.now())) nextMonday = nextMonday.plusDays(7);

        leaveService.createHoliday(HolidayRequest.builder()
                .name("Test Holiday")
                .holidayDate(nextMonday)
                .appliesToAll(true)
                .build(), new UserPrincipal(hr));

        LocalDateTime start = nextMonday.atTime(10, 0);
        LocalDateTime end = nextMonday.atTime(11, 0);

        assertThatThrownBy(() -> interviewService.scheduleInterview(ScheduleInterviewRequest.builder()
                .applicationId(application.getId())
                .roundId(round.getId())
                .scheduledStartTime(start)
                .scheduledEndTime(end)
                .interviewerIds(List.of(interviewer.getId()))
                .build(), new UserPrincipal(hr)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("company holiday");
    }

    @Test
    @DisplayName("Overlapping leave applications should be rejected")
    void testOverlappingLeaveApplication_Rejected() {
        LocalDate candidateDate = LocalDate.now().plusMonths(1);
        while (candidateDate.getDayOfWeek().getValue() > 4) {
            candidateDate = candidateDate.plusDays(1);
        }
        final LocalDate start = candidateDate;
        final LocalDate end = start.plusDays(2);
        final LocalDate overlapStart = start.plusDays(1);
        final LocalDate overlapEnd = end.plusDays(1);

        LeaveApplicationDto leave = leaveService.applyForLeave(LeaveApplicationRequest.builder()
                .leaveType("CASUAL")
                .startDate(start)
                .endDate(end)
                .reason("Vacation trip")
                .build(), new UserPrincipal(interviewer));

        assertThat(leave.getId()).isNotNull();

        // Attempt overlapping leave
        assertThatThrownBy(() -> leaveService.applyForLeave(LeaveApplicationRequest.builder()
                .leaveType("SICK")
                .startDate(overlapStart)
                .endDate(overlapEnd)
                .reason("Doctor visit")
                .build(), new UserPrincipal(interviewer)))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already have an active or pending leave application");
    }

    @Test
    @DisplayName("Successful interview scheduling and interviewer conflict detection")
    void testScheduleInterview_SuccessAndConflictDetection() {
        // Pick next Tuesday at 11:00
        LocalDate nextTue = LocalDate.now().plusDays((9 - LocalDate.now().getDayOfWeek().getValue()) % 7);
        if (nextTue.isEqual(LocalDate.now()) || nextTue.getDayOfWeek().getValue() != 2) {
            nextTue = nextTue.plusDays(7);
        }

        LocalDateTime start = nextTue.atTime(11, 0);
        LocalDateTime end = nextTue.atTime(12, 0);

        InterviewDto scheduled = interviewService.scheduleInterview(ScheduleInterviewRequest.builder()
                .applicationId(application.getId())
                .roundId(round.getId())
                .scheduledStartTime(start)
                .scheduledEndTime(end)
                .interviewerIds(List.of(interviewer.getId()))
                .build(), new UserPrincipal(hr));

        assertThat(scheduled.getId()).isNotNull();
        assertThat(scheduled.getStatus()).isEqualTo("SCHEDULED");

        // Attempt double-booking the same interviewer at 11:30 - 12:30 (overlaps)
        assertThatThrownBy(() -> interviewService.scheduleInterview(ScheduleInterviewRequest.builder()
                .applicationId(application.getId())
                .roundId(round.getId())
                .scheduledStartTime(start.plusMinutes(30))
                .scheduledEndTime(end.plusMinutes(30))
                .interviewerIds(List.of(interviewer.getId()))
                .build(), new UserPrincipal(hr)))
                .isInstanceOf(BadRequestException.class);
    }
}
