package com.ims.backend.config;

import com.ims.backend.modules.users.entity.*;
import com.ims.backend.modules.users.repository.DepartmentRepository;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import com.ims.backend.modules.users.repository.WorkingScheduleRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.boot.CommandLineRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

@Slf4j
@Component
@RequiredArgsConstructor
public class DataInitializer implements CommandLineRunner {

    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final WorkingScheduleRepository workingScheduleRepository;
    private final PasswordEncoder passwordEncoder;

    @Override
    public void run(String... args) {
        log.info("Checking baseline master roles and departments...");

        // 1. Roles
        Role adminRole = roleRepository.findByName(UserRole.ADMIN)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.ADMIN).description("System Administrator").build()));
        Role hrRole = roleRepository.findByName(UserRole.HR)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.HR).description("HR Recruiter").build()));
        Role interviewerRole = roleRepository.findByName(UserRole.INTERVIEWER)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.INTERVIEWER).description("Technical Interviewer").build()));
        Role managerRole = roleRepository.findByName(UserRole.MANAGER)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.MANAGER).description("Hiring Manager").build()));
        Role candidateRole = roleRepository.findByName(UserRole.CANDIDATE)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.CANDIDATE).description("Candidate").build()));

        // 2. Departments
        Department engDept = departmentRepository.findByCode("ENG")
                .orElseGet(() -> departmentRepository.save(Department.builder().name("Engineering").code("ENG").description("Engineering and Architecture").build()));
        Department hrDept = departmentRepository.findByCode("TA")
                .orElseGet(() -> departmentRepository.save(Department.builder().name("Talent Acquisition").code("TA").description("Recruitment and HR Operations").build()));

        // 3. System Users
        if (userRepository.count() == 0) {
            log.info("Bootstrapping initial system users...");

            User admin = User.builder()
                    .username("admin")
                    .fullName("System Administrator")
                    .email("admin@ims.internal")
                    .passwordHash(passwordEncoder.encode("AdminPassword123!"))
                    .role(adminRole)
                    .department(engDept)
                    .designation("Platform Architect")
                    .status(UserStatus.ACTIVE)
                    .mustChangePassword(false)
                    .joiningDate(LocalDate.of(2026, 1, 1))
                    .build();

            User hr = User.builder()
                    .username("hr_sarah")
                    .fullName("Sarah Connor")
                    .email("hr@ims.internal")
                    .passwordHash(passwordEncoder.encode("TempPassword123!"))
                    .role(hrRole)
                    .department(hrDept)
                    .designation("Talent Acquisition Lead")
                    .status(UserStatus.ACTIVE)
                    .mustChangePassword(true)
                    .joiningDate(LocalDate.of(2026, 2, 1))
                    .build();

            User interviewer = User.builder()
                    .username("tech_david")
                    .fullName("David Ross")
                    .email("interviewer@ims.internal")
                    .passwordHash(passwordEncoder.encode("TempPassword123!"))
                    .role(interviewerRole)
                    .department(engDept)
                    .designation("Principal Staff Engineer")
                    .status(UserStatus.ACTIVE)
                    .mustChangePassword(true)
                    .joiningDate(LocalDate.of(2026, 2, 15))
                    .build();

            User manager = User.builder()
                    .username("mgr_elena")
                    .fullName("Elena Miller")
                    .email("manager@ims.internal")
                    .passwordHash(passwordEncoder.encode("TempPassword123!"))
                    .role(managerRole)
                    .department(engDept)
                    .designation("Engineering Manager")
                    .status(UserStatus.ACTIVE)
                    .mustChangePassword(true)
                    .joiningDate(LocalDate.of(2026, 1, 15))
                    .build();

            User candidate = User.builder()
                    .username("cand_alex")
                    .fullName("Alex Mercer")
                    .email("candidate@ims.internal")
                    .passwordHash(passwordEncoder.encode("CandidatePassword123!"))
                    .role(candidateRole)
                    .status(UserStatus.ACTIVE)
                    .mustChangePassword(false)
                    .employmentType("CANDIDATE")
                    .build();

            List<User> savedUsers = userRepository.saveAllAndFlush(List.of(admin, hr, interviewer, manager, candidate));

            // Setup working schedules (Mon-Fri 09:00-18:00) for internal employees
            for (User employee : savedUsers) {
                if (employee.getRole().getName() != UserRole.CANDIDATE) {
                    for (int day = 1; day <= 5; day++) {
                        workingScheduleRepository.save(WorkingSchedule.builder()
                                .user(employee)
                                .dayOfWeek(day)
                                .startTime(LocalTime.of(9, 0))
                                .endTime(LocalTime.of(18, 0))
                                .isWorkingDay(true)
                                .timezone("UTC")
                                .build());
                    }
                }
            }

            log.info("Initialized {} baseline users with roles and standard working schedules.", savedUsers.size());
        }
    }
}
