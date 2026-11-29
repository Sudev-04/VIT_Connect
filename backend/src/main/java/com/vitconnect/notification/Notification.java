package com.vitconnect.notification;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import com.vitconnect.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

@Entity
@Table(name = "notifications")
public class Notification {

    public enum Type { CONNECTION_REQUEST, CONNECTION_ACCEPTED, POST_LIKED, POST_COMMENTED }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "recipient_id", nullable = false, updatable = false)
    private Long recipientId;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "actor_id")
    private User actor;

    @Column(name = "post_id")
    private Long postId;

    @Column(name = "connection_id")
    private Long connectionId;

    @Column(nullable = false)
    private String message;

    @Column(name = "read_at")
    private Instant readAt;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    protected Notification() {
        // for JPA
    }

    Notification(Long recipientId, Type type, User actor, Long postId, Long connectionId, String message) {
        this.recipientId = recipientId;
        this.type = type;
        this.actor = actor;
        this.postId = postId;
        this.connectionId = connectionId;
        this.message = message;
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    public Long getId() { return id; }
    public Long getRecipientId() { return recipientId; }
    public Type getType() { return type; }
    public User getActor() { return actor; }
    public Long getPostId() { return postId; }
    public Long getConnectionId() { return connectionId; }
    public String getMessage() { return message; }
    public Instant getReadAt() { return readAt; }
    public Instant getCreatedAt() { return createdAt; }
}
