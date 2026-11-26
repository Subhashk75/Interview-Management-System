package com.ims.backend.modules.users.service;

import com.ims.backend.common.PageResponse;
import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.audit.service.AuditService;
import com.ims.backend.modules.auth.dto.UserDto;
import com.ims.backend.modules.auth.mapper.UserMapper;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.auth.repository.UserSessionRepository;
import com.ims.backend.modules.auth.service.EmailService;
import com.ims.backend.modules.users.dto.*;
import com.ims.backend.modules.users.entity.*;
import com.ims.backend.modules.users.repository.DepartmentRepository;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserApprovalRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import com.ims.backend.modules.users.specification.UserSpecification;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.security.SecureRandom;
import java.time.Instant;
import java.util.ArrayList;
import java.util.Collections;
import java.util.List;
import java.util.Map;
import java.util.Set;

@Slf4j
@Service
@RequiredArgsConstructor
public class UserService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserApprovalRepository userApprovalRepository;
    private final PasswordEncoder passwordEncoder;
    private final UserMapper userMapper;
    private final AuditService auditService;
    private final EmailService emailService;
    private final UserSessionRepository userSessionRepository;

    private static final String UPPERCASE = "ABCDEFGHJKLMNPQRSTUVWXYZ";
    private static final String LOWERCASE = "abcdefghijkmnpqrstuvwxyz";
    private static final String DIGITS = "23456789";
    private static final String SYMBOLS = "!@#$%";
    private static final String CHAR_POOL = UPPERCASE + LOWERCASE + DIGITS + SYMBOLS;
    private static final SecureRandom RANDOM = new SecureRandom();
    private static final Set<UserRole> PROVISIONABLE_ROLES =
            Set.of(UserRole.HR, UserRole.INTERVIEWER, UserRole.MANAGER);

    @Transactional
    public CreatedUserResponse createUser(CreateUserRequest request, UserPrincipal actor) {
        if (actor == null || actor.getRole() != UserRole.ADMIN) {
            throw new UnauthorizedException("Only an administrator can create internal staff accounts");
        }
        if (!PROVISIONABLE_ROLES.contains(request.getRole())) {
            throw new BadRequestException("Only HR, interviewer, and manager accounts can be provisioned here");
        }

        String email = request.getEmail().trim().toLowerCase();
        String username = request.getUsername().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("An account is already registered with email: " + email);
        }
        if (userRepository.existsByUsername(username)) {
            throw new BadRequestException("An account is already registered with username: " + username);
        }

        Role role = roleRepository.findByName(request.getRole())
                .orElseThrow(() -> new ResourceNotFoundException("Role not found: " + request.getRole()));

        Department department = null;
        if (request.getDepartmentId() != null) {
            department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.getDepartmentId()));
        }

        String rawTempPassword = generateSecureTemporaryPassword();

        // New staff accounts created by admin start as ACTIVE or PENDING_APPROVAL based on policy
        User user = User.builder()
                .username(username)
                .fullName(request.getFullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(rawTempPassword))
                .role(role)
                .department(department)
                .designation(request.getDesignation())
                .employmentType(request.getEmploymentType() != null ? request.getEmploymentType() : "FULL_TIME")
                .phone(request.getPhone())
                .joiningDate(request.getJoiningDate())
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true) // Forced first-login password change
                .build();

        User savedUser = userRepository.save(user);
        try {
            emailService.sendTemporaryCredentialsEmail(savedUser.getEmail(), savedUser.getFullName(), rawTempPassword);
        } catch (IllegalStateException ex) {
            log.error("Temporary credentials email delivery failed for account id {}", savedUser.getId());
            throw new IllegalStateException("Temporary credentials email delivery failed");
        }

        // Record approval trail
        User approver = userRepository.findById(actor.getId()).orElse(null);
        UserApproval approval = UserApproval.builder()
                .user(savedUser)
                .approver(approver)
                .status("APPROVED")
                .decisionNotes("Directly provisioned by Administrator")
                .decidedAt(Instant.now())
                .build();
        userApprovalRepository.save(approval);

        // Audit Logging
        auditService.logAsync(
                actor.getId(),
                actor.getUsername(),
                actor.getRole(),
                "USER_CREATED",
                "USER",
                savedUser.getId(),
                Map.of("email", savedUser.getEmail(), "role", savedUser.getRole().getName().name()),
                null
        );

        log.info("Provisioned user: {} (Role: {}) by admin: {}", email, role.getName(), actor.getUsername());

        return CreatedUserResponse.builder()
                .user(userMapper.toDto(savedUser))
                .build();
    }

    @Transactional(readOnly = true)
    public PageResponse<UserDto> getUsers(String search, UserRole role, Long departmentId, UserStatus status, Pageable pageable) {
        Specification<User> spec = UserSpecification.filterUsers(search, role, departmentId, status);
        Page<UserDto> page = userRepository.findAll(spec, pageable).map(userMapper::toDto);
        return PageResponse.from(page);
    }

    @Transactional(readOnly = true)
    public UserDto getUserById(Long id) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));
        return userMapper.toDto(user);
    }

    @Transactional
    public UserDto updateUser(Long id, UpdateUserRequest request, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        user.setFullName(request.getFullName().trim());
        if (request.getDepartmentId() != null) {
            Department department = departmentRepository.findById(request.getDepartmentId())
                    .orElseThrow(() -> new ResourceNotFoundException("Department not found with id: " + request.getDepartmentId()));
            user.setDepartment(department);
        }
        user.setDesignation(request.getDesignation());
        if (request.getEmploymentType() != null) {
            user.setEmploymentType(request.getEmploymentType());
        }
        user.setPhone(request.getPhone());
        user.setJoiningDate(request.getJoiningDate());

        User updatedUser = userRepository.save(user);

        if (actor != null) {
            auditService.logAsync(
                    actor.getId(),
                    actor.getUsername(),
                    actor.getRole(),
                    "USER_UPDATED",
                    "USER",
                    updatedUser.getId(),
                    Map.of("fullName", updatedUser.getFullName()),
                    null
            );
        }

        return userMapper.toDto(updatedUser);
    }

    @Transactional
    public UserDto updateUserStatus(Long id, UserStatus newStatus, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        UserStatus previousStatus = user.getStatus();
        user.setStatus(newStatus);
        User updated = userRepository.save(user);
        if (newStatus != UserStatus.ACTIVE) {
            userSessionRepository.revokeAllSessionsForUser(id, Instant.now());
        }

        if (actor != null) {
            auditService.logAsync(
                    actor.getId(),
                    actor.getUsername(),
                    actor.getRole(),
                    "USER_STATUS_CHANGED",
                    "USER",
                    updated.getId(),
                    Map.of("previousStatus", previousStatus.name(), "newStatus", newStatus.name()),
                    null
            );
        }

        return userMapper.toDto(updated);
    }

    @Transactional
    public void deleteUser(Long id, UserPrincipal actor) {
        User user = userRepository.findById(id)
                .orElseThrow(() -> new ResourceNotFoundException("User", "id", id));

        user.setDeletedAt(Instant.now());
        user.setStatus(UserStatus.INACTIVE);
        userRepository.save(user);
        userSessionRepository.revokeAllSessionsForUser(id, Instant.now());

        if (actor != null) {
            auditService.logAsync(
                    actor.getId(),
                    actor.getUsername(),
                    actor.getRole(),
                    "USER_DELETED",
                    "USER",
                    user.getId(),
                    Map.of("email", user.getEmail()),
                    null
            );
        }
    }

    @Transactional
    public UserDto approveUserAccount(Long userId, boolean approve, String notes, UserPrincipal admin) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found: " + userId));

        User approver = userRepository.findById(admin.getId()).orElse(null);

        UserApproval approval = userApprovalRepository.findByUser_Id(userId)
                .orElse(UserApproval.builder().user(user).build());

        approval.setApprover(approver);
        approval.setDecidedAt(Instant.now());
        approval.setDecisionNotes(notes);

        if (approve) {
            approval.setStatus("APPROVED");
            user.setStatus(UserStatus.ACTIVE);
        } else {
            approval.setStatus("REJECTED");
            approval.setRejectionReason(notes);
            user.setStatus(UserStatus.INACTIVE);
            userSessionRepository.revokeAllSessionsForUser(userId, Instant.now());
        }

        userApprovalRepository.save(approval);
        User updated = userRepository.save(user);

        auditService.logAsync(
                admin.getId(),
                admin.getUsername(),
                admin.getRole(),
                approve ? "USER_ACCOUNT_APPROVED" : "USER_ACCOUNT_REJECTED",
                "USER",
                user.getId(),
                Map.of("decisionNotes", notes != null ? notes : ""),
                null
        );

        return userMapper.toDto(updated);
    }

    private String generateSecureTemporaryPassword() {
        List<Character> characters = new ArrayList<>(16);
        characters.add(randomCharacter(UPPERCASE));
        characters.add(randomCharacter(LOWERCASE));
        characters.add(randomCharacter(DIGITS));
        characters.add(randomCharacter(SYMBOLS));
        for (int i = characters.size(); i < 16; i++) {
            characters.add(randomCharacter(CHAR_POOL));
        }
        Collections.shuffle(characters, RANDOM);
        StringBuilder password = new StringBuilder(characters.size());
        characters.forEach(password::append);
        return password.toString();
    }

    private char randomCharacter(String characterSet) {
        return characterSet.charAt(RANDOM.nextInt(characterSet.length()));
    }
}
