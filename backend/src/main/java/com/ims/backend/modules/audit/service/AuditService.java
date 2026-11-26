package com.ims.backend.modules.audit.service;

import com.ims.backend.modules.audit.entity.AuditLog;
import com.ims.backend.modules.audit.repository.AuditLogRepository;
import com.ims.backend.modules.users.entity.User;
import com.ims.backend.modules.users.entity.UserRole;
import com.ims.backend.modules.users.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import lombok.extern.slf4j.Slf4j;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Service;

import java.util.Map;

@Slf4j
@Service
@RequiredArgsConstructor
public class AuditService {

    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    @Async
    public void logAsync(
            Long actorId,
            String actorUsername,
            UserRole actorRole,
            String action,
            String entityType,
            Long entityId,
            Map<String, Object> details,
            String ipAddress
    ) {
        try {
            User actor = actorId != null ? userRepository.findById(actorId).orElse(null) : null;
            AuditLog auditLog = AuditLog.builder()
                    .actor(actor)
                    .actorUsername(actorUsername)
                    .actorRole(actorRole != null ? actorRole.name() : null)
                    .action(action)
                    .entityType(entityType)
                    .entityId(entityId)
                    .details(details)
                    .ipAddress(ipAddress)
                    .build();

            auditLogRepository.save(auditLog);
            log.debug("Audit event saved: action={} entityType={} entityId={}", action, entityType, entityId);
        } catch (Exception ex) {
            log.error("Failed to record audit log: action={} entityId={}", action, entityId, ex);
        }
    }

    public Page<AuditLog> getAuditLogsForEntity(String entityType, Long entityId, Pageable pageable) {
        return auditLogRepository.findByEntityTypeAndEntityIdOrderByCreatedAtDesc(entityType, entityId, pageable);
    }
}
