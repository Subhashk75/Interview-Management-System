package com.ims.backend.modules.auth.service;

import com.ims.backend.modules.auth.repository.PasswordResetRateLimitRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.time.Instant;
import java.util.HexFormat;

@Service
@RequiredArgsConstructor
public class PasswordResetRateLimiter {

    private final PasswordResetRateLimitRepository repository;

    @Value("${app.auth.password-reset-rate-limit-window-ms:900000}")
    private long windowMs;

    @Value("${app.auth.password-reset-email-limit:3}")
    private int emailLimit;

    @Value("${app.auth.password-reset-ip-limit:10}")
    private int ipLimit;

    @Transactional
    public boolean allow(String email, String remoteAddress) {
        Instant windowStart = Instant.now().minusMillis(windowMs);
        boolean withinEmailLimit = consume("email:" + email, windowStart, emailLimit);
        boolean withinIpLimit = consume("ip:" + remoteAddress, windowStart, ipLimit);
        return withinEmailLimit && withinIpLimit;
    }

    private boolean consume(String value, Instant windowStart, int limit) {
        String key = sha256(value);
        repository.consume(key, windowStart);
        Integer count = repository.findRequestCount(key);
        return count != null && count <= limit;
    }

    private String sha256(String value) {
        try {
            byte[] digest = MessageDigest.getInstance("SHA-256")
                    .digest(value.getBytes(StandardCharsets.UTF_8));
            return HexFormat.of().formatHex(digest);
        } catch (Exception ex) {
            throw new IllegalStateException("Unable to hash a password reset rate-limit key", ex);
        }
    }
}
