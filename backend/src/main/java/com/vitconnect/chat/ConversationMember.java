package com.vitconnect.chat;

import java.io.Serializable;
import java.time.Instant;
import java.time.temporal.ChronoUnit;
import java.util.Objects;

import com.vitconnect.user.User;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.FetchType;
import jakarta.persistence.Id;
import jakarta.persistence.IdClass;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;

/** One student's membership of one conversation, with how far they've read. */
@Entity
@Table(name = "conversation_members")
@IdClass(ConversationMember.Key.class)
public class ConversationMember {

    @Id
    @Column(name = "conversation_id")
    private Long conversationId;

    @Id
    @Column(name = "user_id")
    private Long userId;

    /** Read-only view of the same user_id column, for showing member names. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "user_id", insertable = false, updatable = false)
    private User user;

    @Column(name = "joined_at", nullable = false, updatable = false)
    private Instant joinedAt;

    @Column(name = "last_read_message_id")
    private Long lastReadMessageId;

    protected ConversationMember() {
        // for JPA
    }

    /** Sets both the id column and the read-only user link, so the member is complete straight away. */
    ConversationMember(Long conversationId, User user) {
        this.conversationId = conversationId;
        this.userId = user.getId();
        this.user = user;
    }

    @PrePersist
    void onCreate() {
        joinedAt = Instant.now().truncatedTo(ChronoUnit.MICROS);
    }

    /** Only moves forward: marking an older message as read never makes newer ones unread again. */
    void markReadUpTo(Long messageId) {
        if (lastReadMessageId == null || messageId > lastReadMessageId) {
            lastReadMessageId = messageId;
        }
    }

    public Long getConversationId() { return conversationId; }
    public Long getUserId() { return userId; }
    public User getUser() { return user; }
    public Long getLastReadMessageId() { return lastReadMessageId; }

    public static class Key implements Serializable {

        private Long conversationId;
        private Long userId;

        public Key() {
        }

        public Key(Long conversationId, Long userId) {
            this.conversationId = conversationId;
            this.userId = userId;
        }

        @Override
        public boolean equals(Object o) {
            return o instanceof Key k && Objects.equals(conversationId, k.conversationId)
                    && Objects.equals(userId, k.userId);
        }

        @Override
        public int hashCode() {
            return Objects.hash(conversationId, userId);
        }
    }
}
