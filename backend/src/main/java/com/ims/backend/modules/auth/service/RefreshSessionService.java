package com.ims.backend.modules.auth.service;

import com.ims.backend.exception.UnauthorizedException;
import com.ims.backend.modules.auth.entity.UserSession;
import com.ims.backend.modules.auth.repository.UserSessionRepository;
import com.ims.backend.modules.users.entity.User;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;
import java.util.UUID;

@Service
@RequiredArgsConstructor
public class RefreshSessionService {

    private final UserSessionRepository userSessionRepository;

    @Value("${app.jwt.refresh-expiration-ms:604800000}")
    private long refreshExpirationMs;

    @Transactional
    public String createRefreshSession(User user, JwtService jwtService, boolean rememberMe) {
        String sessionId = UUID.randomUUID().toString();
        String rawToken = jwtService.generateRefreshToken(user, sessionId);
        
        UserSession session = UserSession.builder()
                .user(user)
                .refreshTokenHash(hash(rawToken))
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .rememberMe(rememberMe)
                .isRevoked(false)
                .build();
        userSessionRepository.save(session);
        return rawToken;
    }

    @Transactional
    public RefreshRotation rotateRefreshSession(String rawToken, JwtService jwtService, User user) {
        String tokenHash = hash(rawToken);
        UserSession session = userSessionRepository.findByRefreshTokenHashForUpdate(tokenHash)
                .orElseThrow(() -> new UnauthorizedException("Invalid refresh session"));

        if (session.isRevoked()) {
            throw new UnauthorizedException("Refresh token has been revoked");
        }

        if (!session.getExpiresAt().isAfter(Instant.now())) {
            session.setRevoked(true);
            session.setRevokedAt(Instant.now());
            userSessionRepository.save(session);
            throw new UnauthorizedException("Refresh token has expired");
        }

        session.setRevoked(true);
        session.setRevokedAt(Instant.now());
        userSessionRepository.save(session);

        String newSessionId = UUID.randomUUID().toString();
        String newRawToken = jwtService.generateRefreshToken(user, newSessionId);

        UserSession newSession = UserSession.builder()
                .user(user)
                .refreshTokenHash(hash(newRawToken))
                .expiresAt(Instant.now().plusMillis(refreshExpirationMs))
                .rememberMe(session.isRememberMe())
                .isRevoked(false)
                .build();
        userSessionRepository.save(newSession);

        String newAccessToken = jwtService.generateAccessToken(user);
        return new RefreshRotation(newAccessToken, newRawToken, session.isRememberMe());
    }

    @Transactional
    public void revokeSession(String rawToken) {
        if (rawToken == null) return;
        userSessionRepository.findByRefreshTokenHash(hash(rawToken)).ifPresent(session -> {
            session.setRevoked(true);
            session.setRevokedAt(Instant.now());
            userSessionRepository.save(session);
        });
    }

    @Transactional
    public void revokeAllForUser(Long userId) {
        userSessionRepository.revokeAllSessionsForUser(userId, Instant.now());
    }

    private String hash(String value) {
        try {
            MessageDigest digest = MessageDigest.getInstance("SHA-256");
            byte[] bytes = digest.digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(bytes);
        } catch (Exception ex) {
            throw new RuntimeException("Hashing failed", ex);
        }
    }

    public record RefreshRotation(String accessToken, String refreshToken, boolean rememberMe) {}
}
