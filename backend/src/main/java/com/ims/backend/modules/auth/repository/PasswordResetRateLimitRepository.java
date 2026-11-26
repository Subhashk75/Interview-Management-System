package com.ims.backend.modules.auth.repository;

import com.ims.backend.modules.auth.entity.PasswordResetToken;
import com.ims.backend.modules.auth.entity.PasswordResetRateLimit;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.repository.query.Param;

import java.time.Instant;

public interface PasswordResetRateLimitRepository extends JpaRepository<PasswordResetRateLimit, String> {

    @Modifying
    @Query(value = """
            INSERT INTO password_reset_rate_limits (request_key, window_started_at, request_count)
            VALUES (:requestKey, CURRENT_TIMESTAMP, 1)
            ON DUPLICATE KEY UPDATE
                request_count = IF(window_started_at <= :windowStart, 1, request_count + 1),
                window_started_at = IF(window_started_at <= :windowStart, CURRENT_TIMESTAMP, window_started_at)
            """, nativeQuery = true)
    int consume(@Param("requestKey") String requestKey, @Param("windowStart") Instant windowStart);

    @Query(value = "SELECT request_count FROM password_reset_rate_limits WHERE request_key = :requestKey", nativeQuery = true)
    Integer findRequestCount(@Param("requestKey") String requestKey);
}
