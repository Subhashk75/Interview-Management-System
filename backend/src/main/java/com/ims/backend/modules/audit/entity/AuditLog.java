package com.ims.backend.modules.audit.entity;

import com.ims.backend.common.BaseEntity;
import com.ims.backend.common.converter.JsonMapConverter;
import com.ims.backend.modules.users.entity.User;
import jakarta.persistence.*;
import lombok.*;

import java.util.Map;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(
    name = "audit_logs",
    indexes = {
        @Index(name = "idx_audit_entity", columnList = "entity_type, entity_id"),
        @Index(name = "idx_audit_actor", columnList = "actor_id, created_at")
    }
)
public class AuditLog extends BaseEntity {

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "actor_username", length = 50)
    private String actorUsername;

    @Column(name = "actor_role", length = 50)
    private String actorRole;

    @Column(name = "action", nullable = false, length = 100)
    private String action; // e.g. USER_CREATED, INTERVIEW_SCHEDULED, LEAVE_APPROVED

    @Column(name = "entity_type", nullable = false, length = 50)
    private String entityType; // USER, JOB, CANDIDATE, INTERVIEW, LEAVE, FEEDBACK

    @Column(name = "entity_id", nullable = false)
    private Long entityId;

    @Convert(converter = JsonMapConverter.class)
    @Column(name = "details", columnDefinition = "JSON")
    private Map<String, Object> details;

    @Column(name = "ip_address", length = 45)
    private String ipAddress;
}
