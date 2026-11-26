package com.ims.backend.modules.auth;

import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.auth.dto.CandidateRegisterRequest;
import com.ims.backend.modules.auth.dto.ChangePasswordRequest;
import com.ims.backend.modules.auth.dto.LoginRequest;
import com.ims.backend.modules.auth.dto.LoginResponse;
import com.ims.backend.modules.auth.dto.ResetPasswordRequest;
import com.ims.backend.modules.auth.entity.PasswordResetToken;
import com.ims.backend.modules.auth.repository.PasswordResetTokenRepository;
import com.ims.backend.modules.auth.repository.UserSessionRepository;
import com.ims.backend.modules.auth.service.AuthService;
import com.ims.backend.modules.auth.service.EmailService;
import com.ims.backend.modules.auth.service.JwtService;
import com.ims.backend.modules.auth.service.PasswordResetRateLimiter;
import com.ims.backend.modules.recruitment.repository.CandidateProfileRepository;
import com.ims.backend.modules.users.entity.Role;
import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.entity.UserApproval;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.entity.UserStatus;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserApprovalRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.AutoConfigureMockMvc;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.test.mock.mockito.MockBean;
import org.springframework.http.MediaType;
import jakarta.servlet.http.Cookie;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

import static org.hamcrest.Matchers.containsString;
import static org.junit.jupiter.api.Assertions.*;
import static org.mockito.ArgumentMatchers.anyString;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.content;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

@SpringBootTest
@AutoConfigureMockMvc
class AuthServiceTest {

    @Autowired
    private AuthService authService;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private RoleRepository roleRepository;

    @Autowired
    private com.ims.backend.modules.users.repository.WorkingScheduleRepository workingScheduleRepository;

    @Autowired
    private UserSessionRepository userSessionRepository;

    @Autowired
    private PasswordResetTokenRepository passwordResetTokenRepository;

    @Autowired
    private CandidateProfileRepository candidateProfileRepository;

    @Autowired
    private UserApprovalRepository userApprovalRepository;

    @Autowired
    private PasswordEncoder passwordEncoder;

    @Autowired
    private JwtService jwtService;

    @Autowired
    private MockMvc mockMvc;

    @MockBean
    private EmailService emailService;

    @MockBean
    private PasswordResetRateLimiter passwordResetRateLimiter;

    private User testUser;

    @BeforeEach
    void setUp() {
        userSessionRepository.deleteAll();
        passwordResetTokenRepository.deleteAll();
        candidateProfileRepository.deleteAll();
        userApprovalRepository.deleteAll();
        workingScheduleRepository.deleteAll();
        userRepository.deleteAll();
        when(passwordResetRateLimiter.allow(anyString(), anyString())).thenReturn(true);

        Role hrRole = roleRepository.findByName(UserRole.HR)
                .orElseGet(() -> roleRepository.save(Role.builder().name(UserRole.HR).description("HR").build()));

        testUser = User.builder()
                .username("test_hr")
                .fullName("Test Recruiter")
                .email("test.hr@ims.internal")
                .passwordHash(passwordEncoder.encode("TempSecret123!"))
                .role(hrRole)
                .status(UserStatus.ACTIVE)
                .mustChangePassword(true)
                .build();

        testUser = userRepository.save(testUser);
    }

    @Test
    void testLoginSuccess_ReturnsTokensAndPreservesFlag() {
        LoginResponse response = authService.login(validLoginRequest());

        assertNotNull(response.getAccessToken());
        assertNotNull(response.getRefreshToken());
        assertEquals(testUser.getEmail(), response.getUser().getEmail());
        assertTrue(response.getUser().isMustChangePassword());
        assertTrue(jwtService.isPasswordChangeRequired(response.getAccessToken()));
    }

    @Test
    void testLoginFailure_InvalidPasswordThrowsException() {
        LoginRequest request = LoginRequest.builder()
                .email(testUser.getEmail())
                .password("WrongPassword999!")
                .build();

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void testLoginFailure_UnknownEmailUsesGenericCredentialsError() {
        LoginRequest request = LoginRequest.builder()
                .email("unknown@ims.internal")
                .password("WrongPassword999!")
                .build();

        assertThrows(BadCredentialsException.class, () -> authService.login(request));
    }

    @Test
    void testLoginFailure_PendingAccountIsRejected() {
        testUser.setStatus(UserStatus.PENDING_APPROVAL);
        userRepository.save(testUser);

        assertThrows(BadCredentialsException.class, () -> authService.login(validLoginRequest()));
    }

    @Test
    void testLoginFailure_RejectedApprovalIsRejected() {
        userApprovalRepository.save(UserApproval.builder()
                .user(testUser)
                .status("REJECTED")
                .build());

        assertThrows(BadCredentialsException.class, () -> authService.login(validLoginRequest()));
    }

    @Test
    void testSignupCreatesCandidateUserAndProfileWithoutPlaceholderResume() {
        Role candidateRole = roleRepository.findByName(UserRole.CANDIDATE)
                .orElseGet(() -> roleRepository.save(Role.builder()
                        .name(UserRole.CANDIDATE)
                        .description("Candidate")
                        .build()));

        authService.registerCandidate(candidateRequest("candidate_new", "new.candidate@example.test"));

        User candidate = userRepository.findByEmail("new.candidate@example.test").orElseThrow();
        assertEquals(candidateRole.getId(), candidate.getRole().getId());
        assertEquals(UserStatus.ACTIVE, candidate.getStatus());
        assertFalse(candidate.isMustChangePassword());
        var profile = candidateProfileRepository.findByEmail("new.candidate@example.test").orElseThrow();
        assertEquals(candidate.getId(), profile.getUser().getId());
        assertNull(profile.getResumeUrl());
        assertNull(profile.getResumeFilename());
    }

    @Test
    void testSignupRejectsDuplicateEmail() {
        assertThrows(BadRequestException.class, () -> authService.registerCandidate(
                candidateRequest("new_candidate", testUser.getEmail())
        ));
    }

    @Test
    void testSignupRejectsDuplicateUsername() {
        assertThrows(BadRequestException.class, () -> authService.registerCandidate(
                candidateRequest(testUser.getUsername(), "new.candidate@example.test")
        ));
    }

    @Test
    void testForgotPasswordStoresOnlyHashedTokenAndUsesEmail() {
        authService.forgotPassword(testUser.getEmail(), "127.0.0.1");

        var tokenCaptor = org.mockito.ArgumentCaptor.forClass(String.class);
        verify(emailService).sendPasswordResetEmail(eq(testUser.getEmail()), tokenCaptor.capture());
        String rawToken = tokenCaptor.getValue();
        PasswordResetToken saved = passwordResetTokenRepository.findAll().get(0);
        assertNotEquals(rawToken, saved.getTokenHash());
        assertEquals(hash(rawToken), saved.getTokenHash());
        assertTrue(saved.getExpiresAt().isAfter(Instant.now()));
    }

    @Test
    void testLoginResponseUsesHttpOnlyRefreshCookieOnly() throws Exception {
        String response = mockMvc.perform(post("/api/v1/auth/login")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "email": "test.hr@ims.internal",
                                  "password": "TempSecret123!",
                                  "rememberMe": true
                                }
                                """))
                .andExpect(status().isOk())
                .andExpect(result -> assertTrue(result.getResponse().getHeader("Set-Cookie").contains("HttpOnly")))
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains("refreshToken"));
        assertFalse(response.contains("TempSecret123!"));
    }

    @Test
    void testLogoutRevokesRefreshCookieWithoutAccessTokenAndClearsCookie() throws Exception {
        LoginResponse login = authService.login(validLoginRequest());

        mockMvc.perform(post("/api/v1/auth/logout")
                        .cookie(new Cookie("ims_refresh_token", login.getRefreshToken())))
                .andExpect(status().isOk())
                .andExpect(result -> assertTrue(result.getResponse().getHeader("Set-Cookie").contains("Max-Age=0")));

        assertTrue(userSessionRepository.findAll().get(0).isRevoked());
    }

    @Test
    void testResetPasswordRejectsUnknownToken() {
        assertThrows(BadRequestException.class, () -> authService.resetPassword(resetRequest("unknown-token")));
    }

    @Test
    void testValidationErrorsNeverReturnPasswordOrResetToken() throws Exception {
        String secretToken = "private-reset-token";
        String secretPassword = "weak-private-password";

        String response = mockMvc.perform(post("/api/v1/auth/reset-password")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "token": "%s",
                                  "newPassword": "%s",
                                  "confirmPassword": "%s"
                                }
                                """.formatted(secretToken, secretPassword, secretPassword)))
                .andExpect(status().isBadRequest())
                .andReturn()
                .getResponse()
                .getContentAsString();

        assertFalse(response.contains(secretToken));
        assertFalse(response.contains(secretPassword));
    }

    @Test
    void testResetPasswordRejectsExpiredToken() {
        saveResetToken("expired-token", Instant.now().minusSeconds(1), null);

        BadRequestException exception = assertThrows(
                BadRequestException.class,
                () -> authService.resetPassword(resetRequest("expired-token"))
        );
        assertTrue(exception.getMessage().contains("expired"));
    }

    @Test
    void testResetPasswordRejectsReusedToken() {
        saveResetToken("used-token", Instant.now().plusSeconds(60), Instant.now());

        assertThrows(BadRequestException.class, () -> authService.resetPassword(resetRequest("used-token")));
    }

    @Test
    void testResetPasswordUpdatesHashAndRevokesSessions() {
        LoginResponse login = authService.login(validLoginRequest());
        saveResetToken("valid-token", Instant.now().plusSeconds(60), null);

        authService.resetPassword(resetRequest("valid-token"));

        User updated = userRepository.findById(testUser.getId()).orElseThrow();
        assertTrue(passwordEncoder.matches("NewSecurePassword123!", updated.getPasswordHash()));
        assertFalse(updated.isMustChangePassword());
        assertTrue(userSessionRepository.findAll().stream().allMatch(session -> session.isRevoked()));
        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(login.getRefreshToken()));
    }

    @Test
    void testRefreshRotatesAndRevokesPreviousSession() {
        LoginResponse first = authService.login(validLoginRequest());

        LoginResponse rotated = authService.refreshToken(first.getRefreshToken());

        assertNotEquals(first.getRefreshToken(), rotated.getRefreshToken());
        assertEquals(2, userSessionRepository.count());
        assertEquals(1, userSessionRepository.findAll().stream().filter(session -> session.isRevoked()).count());
        assertThrows(UnauthorizedException.class, () -> authService.refreshToken(first.getRefreshToken()));
    }

    @Test
    void testLogoutRevokesRefreshSession() {
        LoginResponse login = authService.login(validLoginRequest());

        authService.logout(login.getRefreshToken());

        assertTrue(userSessionRepository.findAll().get(0).isRevoked());
    }

    @Test
    void testFirstLoginTokenCannotAccessBusinessEndpointBeforePasswordChange() throws Exception {
        LoginResponse login = authService.login(validLoginRequest());

        mockMvc.perform(get("/api/v1/users")
                        .header("Authorization", "Bearer " + login.getAccessToken()))
                .andExpect(status().isForbidden())
                .andExpect(content().string(containsString("PASSWORD_CHANGE_REQUIRED")));
    }

    @Test
    @WithMockUser(authorities = "ROLE_CANDIDATE")
    void testRoleAuthorizationRejectsCandidateFromCreatingStaffUsers() throws Exception {
        mockMvc.perform(post("/api/v1/users")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("""
                                {
                                  "username": "staff_user",
                                  "fullName": "Staff User",
                                  "email": "staff@example.test",
                                  "role": "INTERVIEWER"
                                }
                                """))
                .andExpect(status().isForbidden());
    }

    @Test
    void testChangePasswordSuccess_ClearsFlag() {
        ChangePasswordRequest request = ChangePasswordRequest.builder()
                .currentPassword("TempSecret123!")
                .newPassword("NewBrandSecret456!")
                .confirmPassword("NewBrandSecret456!")
                .build();

        LoginResponse response = authService.changePassword(testUser.getId(), request);

        assertFalse(response.getUser().isMustChangePassword());
        User updatedUser = userRepository.findById(testUser.getId()).orElseThrow();
        assertFalse(updatedUser.isMustChangePassword());
        assertTrue(passwordEncoder.matches("NewBrandSecret456!", updatedUser.getPasswordHash()));
    }

    private LoginRequest validLoginRequest() {
        return LoginRequest.builder()
                .email(testUser.getEmail())
                .password("TempSecret123!")
                .build();
    }

    private CandidateRegisterRequest candidateRequest(String username, String email) {
        return CandidateRegisterRequest.builder()
                .username(username)
                .fullName("New Candidate")
                .email(email)
                .password("CandidateSecret123!")
                .confirmPassword("CandidateSecret123!")
                .termsAccepted(true)
                .phone("+1-555-0100")
                .build();
    }

    private ResetPasswordRequest resetRequest(String token) {
        ResetPasswordRequest request = new ResetPasswordRequest();
        request.setToken(token);
        request.setNewPassword("NewSecurePassword123!");
        request.setConfirmPassword("NewSecurePassword123!");
        return request;
    }

    private void saveResetToken(String rawToken, Instant expiresAt, Instant usedAt) {
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .user(testUser)
                .tokenHash(hash(rawToken))
                .expiresAt(expiresAt)
                .usedAt(usedAt)
                .build());
    }

    private String hash(String value) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8)));
        } catch (Exception ex) {
            throw new IllegalStateException(ex);
        }
    }
}
