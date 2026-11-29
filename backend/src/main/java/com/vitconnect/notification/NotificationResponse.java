package com.vitconnect.notification;

import java.time.Instant;

import com.vitconnect.user.AuthorSummary;

public record NotificationResponse(Long id, Notification.Type type, AuthorSummary actor, Long postId,
        Long connectionId, String message, boolean read, Instant createdAt) {

    static NotificationResponse from(Notification n) {
        return new NotificationResponse(n.getId(), n.getType(),
                n.getActor() == null ? null : AuthorSummary.from(n.getActor()), n.getPostId(), n.getConnectionId(),
                n.getMessage(), n.getReadAt() != null, n.getCreatedAt());
    }
}
