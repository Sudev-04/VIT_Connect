package com.vitconnect.admin;

import org.springframework.stereotype.Component;

import com.vitconnect.auth.AuthUser;

/** Records what admins do. Called inside the same transaction as the action, so both succeed or neither. */
@Component
public class AuditLog {

    private final AdminActionRepository actions;

    public AuditLog(AdminActionRepository actions) {
        this.actions = actions;
    }

    public void record(AuthUser admin, AdminAction.Type type, String targetType, Long targetId, String summary) {
        actions.save(new AdminAction(admin.id(), admin.email(), type, targetType, targetId, summary));
    }
}
