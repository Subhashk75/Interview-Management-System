package com.ims.backend.modules.auth.service;

import com.ims.backend.exception.BadRequestException;
import com.ims.backend.exception.ResourceNotFoundException;
import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.auth.dto.*;
import com.ims.backend.modules.auth.entity.PasswordResetToken;
import com.ims.backend.modules.auth.mapper.UserMapper;
import com.ims.backend.modules.auth.repository.PasswordResetTokenRepository;
import com.ims.backend.modules.recruitment.entity.CandidateProfile;
import com.ims.backend.modules.recruitment.repository.CandidateProfileRepository;
import com.ims.backend.modules.users.entity.Role;
import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.entity.UserStatus;
import com.ims.backend.modules.users.repository.RoleRepository;
import com.ims.backend.modules.users.repository.UserApprovalRepository;
import com.ims.backend.modules.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.security.authentication.BadCredentialsException;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.SecureRandom;
import java.time.Instant;
import java.util.Base64;
import java.util.HexFormat;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuthService {

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final CandidateProfileRepository candidateProfileRepository;
    private final UserApprovalRepository userApprovalRepository;
    private final PasswordResetTokenRepository passwordResetTokenRepository;
    private final PasswordEncoder passwordEncoder;
    private final JwtService jwtService;
    private final UserMapper userMapper;
    private final RefreshSessionService refreshSessionService;
    private final PasswordResetRateLimiter passwordResetRateLimiter;
    private final EmailService emailService;

    private static final SecureRandom SECURE_RANDOM = new SecureRandom();

    @Value("${app.auth.password-reset-token-expiration-ms:900000}")
    private long passwordResetTokenExpirationMs;

    @Transactional
    public LoginResponse login(LoginRequest request) {
        String identifier = request.getEmail().trim().toLowerCase();
        User user = userRepository.findByEmailOrUsername(identifier)
                .orElseThrow(() -> new BadCredentialsException("Invalid credentials"));

        if (!passwordEncoder.matches(request.getPassword(), user.getPasswordHash())) {
            throw new BadCredentialsException("Invalid credentials");
        }

        if (!user.isActive() || isApprovalPending(user)) {
            throw new BadCredentialsException("Invalid credentials");
        }

        String accessToken = jwtService.generateAccessToken(user);
        String refreshToken = refreshSessionService.createRefreshSession(user, jwtService, request.isRememberMe());

        log.info("User logged in successfully: {} (Role: {})", user.getId(), user.getRole().getName());

        return LoginResponse.builder()
                .accessToken(accessToken)
                .refreshToken(refreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessExpirationMs() / 1000)
                .rememberMe(request.isRememberMe())
                .user(userMapper.toDto(user))
                .build();
    }

    @Transactional
    public UserDto registerCandidate(CandidateRegisterRequest request) {
        if (!request.getPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("Password and confirm password do not match");
        }

        String email = request.getEmail().trim().toLowerCase();
        String username = request.getUsername().trim().toLowerCase();

        if (userRepository.existsByEmail(email)) {
            throw new BadRequestException("An account is already registered with this email: " + email);
        }
        if (userRepository.existsByUsername(username)) {
            throw new BadRequestException("An account is already registered with this username: " + username);
        }

        Role candidateRole = roleRepository.findByName(UserRole.CANDIDATE)
                .orElseThrow(() -> new ResourceNotFoundException("Candidate role not found"));

        User user = User.builder()
                .username(username)
                .fullName(request.getFullName().trim())
                .email(email)
                .passwordHash(passwordEncoder.encode(request.getPassword()))
                .role(candidateRole)
                .phone(request.getPhone())
                .status(UserStatus.ACTIVE)
                .mustChangePassword(false)
                .employmentType("CANDIDATE")
                .build();

        User savedUser = userRepository.save(user);

        CandidateProfile profile = candidateProfileRepository.findByEmail(email)
                .orElseGet(() -> {
            String[] names = request.getFullName().trim().split("\\s+", 2);
            return CandidateProfile.builder()
                    .firstName(names[0])
                    .lastName(names.length > 1 ? names[1] : "")
                    .email(email)
                    .phone(request.getPhone())
                    .source("CAREER_PORTAL")
                    .build();
        });
        if (profile.getUser() != null) {
            throw new BadRequestException("A candidate account is already linked to this profile");
        }
        profile.setUser(savedUser);
        if (profile.getPhone() == null) {
            profile.setPhone(request.getPhone());
        }
        candidateProfileRepository.save(profile);

        log.info("Candidate registered successfully: {}", savedUser.getId());
        return userMapper.toDto(savedUser);
    }

    @Transactional
    public void forgotPassword(String requestedEmail, String remoteAddress) {
        String email = requestedEmail.trim().toLowerCase();
        if (!passwordResetRateLimiter.allow(email, remoteAddress == null ? "unknown" : remoteAddress)) {
            return;
        }

        User user = userRepository.findByEmailForUpdate(email).orElse(null);
        if (user == null || !user.isActive()) {
            return;
        }

        String rawToken = generateSecureResetToken();
        Instant now = Instant.now();
        passwordResetTokenRepository.invalidateActiveTokens(user.getId(), now);
        passwordResetTokenRepository.save(PasswordResetToken.builder()
                .user(user)
                .tokenHash(sha256(rawToken))
                .expiresAt(now.plusMillis(passwordResetTokenExpirationMs))
                .build());
        try {
            emailService.sendPasswordResetEmail(user.getEmail(), rawToken);
        } catch (IllegalStateException ex) {
            log.error("Password reset email delivery failed for account id {}", user.getId());
        }
    }

    @Transactional
    public void resetPassword(ResetPasswordRequest request) {
        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match");
        }

        Instant now = Instant.now();
        String tokenHash = sha256(request.getToken());
        Long userId = passwordResetTokenRepository.findUserIdByTokenHash(tokenHash)
                .orElseThrow(() -> new BadRequestException("Reset link is invalid or has expired."));
        User user = userRepository.findByIdForUpdate(userId)
                .orElseThrow(() -> new BadRequestException("Reset link is invalid or has expired."));
        PasswordResetToken resetToken = passwordResetTokenRepository
                .findByTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new BadRequestException("Reset link is invalid or has expired."));

        if (!resetToken.getUser().getId().equals(userId)) {
            throw new BadRequestException("Reset link is invalid or has expired.");
        }
        if (resetToken.getUsedAt() != null) {
            throw new BadRequestException("Reset link has already been used. Request a new link.");
        }
        if (!resetToken.getExpiresAt().isAfter(now)) {
            throw new BadRequestException("Reset link has expired. Request a new link.");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);

        passwordResetTokenRepository.invalidateActiveTokens(user.getId(), now);
        refreshSessionService.revokeAllForUser(user.getId());
    }

    @Transactional
    public LoginResponse refreshToken(String token) {
        if (!jwtService.validateToken(token) || !jwtService.isRefreshToken(token)) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        Long userId = jwtService.extractUserId(token);
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!user.isActive() || isApprovalPending(user)) {
            throw new UnauthorizedException("Invalid or expired refresh token");
        }

        RefreshSessionService.RefreshRotation rotation =
                refreshSessionService.rotateRefreshSession(token, jwtService, user);

        return LoginResponse.builder()
                .accessToken(rotation.accessToken())
                .refreshToken(rotation.refreshToken())
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessExpirationMs() / 1000)
                .rememberMe(rotation.rememberMe())
                .user(userMapper.toDto(user))
                .build();
    }

    public void logout(String refreshToken) {
        if (refreshToken != null) {
            refreshSessionService.revokeSession(refreshToken);
        }
    }

    @Transactional
    public LoginResponse changePassword(Long userId, ChangePasswordRequest request) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));

        if (!passwordEncoder.matches(request.getCurrentPassword(), user.getPasswordHash())) {
            throw new BadRequestException("Current password does not match records");
        }

        if (!request.getNewPassword().equals(request.getConfirmPassword())) {
            throw new BadRequestException("New password and confirm password do not match");
        }

        if (passwordEncoder.matches(request.getNewPassword(), user.getPasswordHash())) {
            throw new BadRequestException("New password cannot be identical to current password");
        }

        user.setPasswordHash(passwordEncoder.encode(request.getNewPassword()));
        user.setMustChangePassword(false);
        userRepository.save(user);

        refreshSessionService.revokeAllForUser(userId);
        String newAccessToken = jwtService.generateAccessToken(user);
        String newRefreshToken = refreshSessionService.createRefreshSession(user, jwtService, false);

        return LoginResponse.builder()
                .accessToken(newAccessToken)
                .refreshToken(newRefreshToken)
                .tokenType("Bearer")
                .expiresIn(jwtService.getAccessExpirationMs() / 1000)
                .user(userMapper.toDto(user))
                .build();
    }

    @Transactional(readOnly = true)
    public UserDto getCurrentUser(Long userId) {
        User user = userRepository.findById(userId)
                .orElseThrow(() -> new ResourceNotFoundException("User not found with id: " + userId));
        return userMapper.toDto(user);
    }

    private boolean isApprovalPending(User user) {
        return userApprovalRepository.findByUser_Id(user.getId())
                .map(approval -> !"APPROVED".equalsIgnoreCase(approval.getStatus()))
                .orElse(false);
    }

    private String generateSecureResetToken() {
        byte[] bytes = new byte[32];
        SECURE_RANDOM.nextBytes(bytes);
        return Base64.getUrlEncoder().withoutPadding().encodeToString(bytes);
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash password reset token", ex);
        }
    }
}
