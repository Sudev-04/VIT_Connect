package com.vitconnect.chat;

import java.time.Instant;
import java.time.temporal.ChronoUnit;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** A 1:1 (DIRECT) or GROUP chat. Members live in conversation_members. */
@Entity
@Table(name = "conversations")
public class Conversation {

    public enum Type { DIRECT, GROUP }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private Type type;

    private String title;

    @Column(name = "direct_key")
    private String directKey;

    @Column(name = "created_by")
    private Long createdBy;

    @Column(name = "created_at", nullable = false, updatable = false)
    private Instant createdAt;

    @Column(name = "last_message_at")
    private Instant lastMessageAt;

    protected Conversation() {
        // for JPA
    }

    static Conversation direct(Long a, Long b) {
        Conversation c = new Conversation();
        c.type = Type.DIRECT;
        c.directKey = directKey(a, b);
        c.createdBy = a;
        return c;
    }

    static Conversation group(String title, Long createdBy) {
        Conversation c = new Conversation();
        c.type = Type.GROUP;
        c.title = title;
        c.createdBy = createdBy;
        return c;
    }

    /** Same key whichever student starts the chat: "3:8" for users 3 and 8. */
    static String directKey(Long a, Long b) {
        return Math.min(a, b) + ":" + Math.max(a, b);
    }

    @PrePersist
    void onCreate() {
        createdAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    void touch(Instant at) {
        lastMessageAt = at;
    }

    public Long getId() { return id; }
    public Type getType() { return type; }
    public String getTitle() { return title; }
    public String getDirectKey() { return directKey; }
    public Long getCreatedBy() { return createdBy; }
    public Instant getCreatedAt() { return createdAt; }
    public Instant getLastMessageAt() { return lastMessageAt; }
}
