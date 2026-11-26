package com.ims.backend.modules.users;

import com.ims.backend.common.PageResponse;
import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.modules.audit.service.AuditService;
import com.ims.backend.modules.auth.dto.UserDto;
import com.ims.backend.modules.auth.mapper.UserMapper;
import com.ims.backend.modules.auth.repository.UserSessionRepository;
import com.ims.backend.modules.auth.security.UserPrincipal;
import com.ims.backend.modules.auth.service.EmailService;
import com.ims.backend.modules.users.dto.*;
import com.ims.backend.modules.users.entity.*;
import com.ims.backend.modules.users.repository.DepartmentRepository;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserApprovalRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import com.ims.backend.modules.users.service.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageImpl;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;

import java.util.*;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

@ExtendWith(MockitoExtension.class)
class UserServiceTest {

    @Mock
    private UserRepository userRepository;

    @Mock
    private RoleRepository roleRepository;

    @Mock
    private DepartmentRepository departmentRepository;

    @Mock
    private UserApprovalRepository userApprovalRepository;

    @Mock
    private PasswordEncoder passwordEncoder;

    @Mock
    private UserMapper userMapper;

    @Mock
    private AuditService auditService;

    @Mock
    private EmailService emailService;

    @Mock
    private UserSessionRepository userSessionRepository;

    @InjectMocks
    private UserService userService;

    private Role adminRole;
    private Role interviewerRole;
    private User adminUser;
    private UserPrincipal adminPrincipal;
    private User sampleUser;
    private UserDto sampleUserDto;

    @BeforeEach
    void setUp() {
        adminRole = Role.builder().name(UserRole.ADMIN).description("Admin").build();
        adminRole.setId(1L);

        interviewerRole = Role.builder().name(UserRole.INTERVIEWER).description("Interviewer").build();
        interviewerRole.setId(3L);

        adminUser = User.builder()
                .username("admin")
                .fullName("System Administrator")
                .email("admin@ims.internal")
                .role(adminRole)
                .status(UserStatus.ACTIVE)
                .build();
        adminUser.setId(1L);

        adminPrincipal = new UserPrincipal(adminUser);

        sampleUser = User.builder()
                .username("jane_doe")
                .fullName("Jane Doe")
                .email("jane.doe@ims.internal")
                .role(interviewerRole)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .build();
        sampleUser.setId(10L);

        sampleUserDto = UserDto.builder()
                .id(10L)
                .username("jane_doe")
                .fullName("Jane Doe")
                .email("jane.doe@ims.internal")
                .role(UserRole.INTERVIEWER)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .build();
    }

    @Test
    @DisplayName("Should successfully provision a new user with auto-generated temporary password")
    void createUser_Success() {
        CreateUserRequest request = CreateUserRequest.builder()
                .username("asmith")
                .fullName("Alex Smith")
                .email("alex.smith@ims.internal")
                .role(UserRole.INTERVIEWER)
                .build();

        when(userRepository.existsByEmail("alex.smith@ims.internal")).thenReturn(false);
        when(userRepository.existsByUsername("asmith")).thenReturn(false);
        when(roleRepository.findByName(UserRole.INTERVIEWER)).thenReturn(Optional.of(interviewerRole));
        when(passwordEncoder.encode(any(String.class))).thenReturn("$2a$12$hashedPassword");
        when(userRepository.save(any(User.class))).thenAnswer(invocation -> {
            User saved = invocation.getArgument(0);
            saved.setId(11L);
            return saved;
        });
        when(userRepository.findById(1L)).thenReturn(Optional.of(adminUser));
        when(userMapper.toDto(any(User.class))).thenReturn(sampleUserDto);

        CreatedUserResponse response = userService.createUser(request, adminPrincipal);

        assertThat(response).isNotNull();
        assertThat(response.getUser()).isNotNull();
        verify(emailService).sendTemporaryCredentialsEmail(
                eq("alex.smith@ims.internal"),
                eq("Alex Smith"),
                any(String.class)
        );
        verify(userRepository, times(1)).save(any(User.class));
        verify(userApprovalRepository, times(1)).save(any(UserApproval.class));
    }

    @Test
    @DisplayName("Should reject user creation when email already exists")
    void createUser_DuplicateEmail_ThrowsBadRequest() {
        CreateUserRequest request = CreateUserRequest.builder()
                .username("asmith")
                .fullName("Alex Smith")
                .email("existing@ims.internal")
                .role(UserRole.INTERVIEWER)
                .build();

        when(userRepository.existsByEmail("existing@ims.internal")).thenReturn(true);

        assertThatThrownBy(() -> userService.createUser(request, adminPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("already registered with email");

        verify(userRepository, never()).save(any(User.class));
    }

    @Test
    @DisplayName("Should reject roles outside internal staff provisioning")
    void createUser_RejectsAdminAndCandidateRoles() {
        CreateUserRequest request = CreateUserRequest.builder()
                .username("candidate")
                .fullName("Public Candidate")
                .email("candidate@example.test")
                .role(UserRole.CANDIDATE)
                .build();

        assertThatThrownBy(() -> userService.createUser(request, adminPrincipal))
                .isInstanceOf(BadRequestException.class)
                .hasMessageContaining("Only HR, interviewer, and manager");

        request.setRole(UserRole.ADMIN);
        assertThatThrownBy(() -> userService.createUser(request, adminPrincipal))
                .isInstanceOf(BadRequestException.class);

        verify(userRepository, never()).save(any(User.class));
        verify(emailService, never()).sendTemporaryCredentialsEmail(anyString(), anyString(), anyString());
    }

    @Test
    @DisplayName("Should revoke refresh sessions when a user is deactivated")
    void updateUserStatus_DeactivationRevokesSessions() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleUser));
        when(userRepository.save(sampleUser)).thenReturn(sampleUser);
        when(userMapper.toDto(sampleUser)).thenReturn(sampleUserDto);

        userService.updateUserStatus(10L, UserStatus.INACTIVE, adminPrincipal);

        verify(userSessionRepository).revokeAllSessionsForUser(eq(10L), any());
    }

    @Test
    @DisplayName("Should retrieve paginated users list")
    void getUsers_ReturnsPageResponse() {
        Pageable pageable = PageRequest.of(0, 10);
        Page<User> page = new PageImpl<>(List.of(sampleUser), pageable, 1);

        when(userRepository.findAll(any(Specification.class), eq(pageable))).thenReturn(page);
        when(userMapper.toDto(sampleUser)).thenReturn(sampleUserDto);

        PageResponse<UserDto> response = userService.getUsers(null, null, null, null, pageable);

        assertThat(response.getContent()).hasSize(1);
        assertThat(response.getTotalElements()).isEqualTo(1);
    }

    @Test
    @DisplayName("Should retrieve user by id successfully")
    void getUserById_Success() {
        when(userRepository.findById(10L)).thenReturn(Optional.of(sampleUser));
        when(userMapper.toDto(sampleUser)).thenReturn(sampleUserDto);

        UserDto result = userService.getUserById(10L);

        assertThat(result.getId()).isEqualTo(10L);
        assertThat(result.getUsername()).isEqualTo("jane_doe");
    }

    @Test
    @DisplayName("Should throw ResourceNotFoundException when user id not found")
    void getUserById_NotFound() {
        when(userRepository.findById(999L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> userService.getUserById(999L))
                .isInstanceOf(ResourceNotFoundException.class);
    }
}
