package com.ims.backend.modules.auth.repository;

import com.ims.backend.modules.auth.entity.UserSession;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.time.Instant;
import java.util.Optional;

@Repository
public interface UserSessionRepository extends JpaRepository<UserSession, Long> {

    Optional<UserSession> findByRefreshTokenHash(String refreshTokenHash);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT s FROM UserSession s WHERE s.refreshTokenHash = :tokenHash")
    Optional<UserSession> findByRefreshTokenHashForUpdate(@Param("tokenHash") String tokenHash);

    @Modifying
    @Query("UPDATE UserSession s SET s.isRevoked = true, s.revokedAt = :revokedAt WHERE s.user.id = :userId AND s.isRevoked = false")
    int revokeAllSessionsForUser(@Param("userId") Long userId, @Param("revokedAt") Instant revokedAt);
}
