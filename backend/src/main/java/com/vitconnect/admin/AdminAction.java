package com.vitconnect.admin;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.Table;

/** One entry in the moderation audit log (table admin_actions, V6). Written once, never changed. */
@Entity
@Table(name = "admin_actions")
public class AdminAction {

    public enum Type { BAN_USER, UNBAN_USER, DELETE_USER, DELETE_POST, DELETE_COMMENT }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "admin_id")
    private Long adminId;

    @Column(name = "admin_email", nullable = false)
    private String adminEmail;

    @Column(nullable = false)
    @jakarta.persistence.Enumerated(jakarta.persistence.EnumType.STRING)
    private Type action;

    @Column(name = "target_type", nullable = false)
    private String targetType;

    @Column(name = "target_id", nullable = false)
    private Long targetId;

    @Column(nullable = false)
    private String summary;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected AdminAction() {
    }

    AdminAction(Long adminId, String adminEmail, Type action, String targetType, Long targetId, String summary) {
        this.adminId = adminId;
        this.adminEmail = adminEmail;
        this.action = action;
        this.targetType = targetType;
        this.targetId = targetId;
        this.summary = summary.length() > 300 ? summary.substring(0, 297) + "..." : summary;
        this.createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public Long getAdminId() { return adminId; }
    public String getAdminEmail() { return adminEmail; }
    public Type getAction() { return action; }
    public String getTargetType() { return targetType; }
    public Long getTargetId() { return targetId; }
    public String getSummary() { return summary; }
    public Instant getCreatedAt() { return createdAt; }
}
