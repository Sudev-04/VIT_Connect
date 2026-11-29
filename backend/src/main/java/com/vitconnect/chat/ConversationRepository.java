package com.vitconnect.chat;

import java.time.Instant;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationRepository extends JpaRepository<Conversation, Long> {

    Optional<Conversation> findByDirectKey(String directKey);

    /**
     * My conversations, most recently active first, with the last message and my unread count.
     * Written in SQL because it needs a LATERAL join ("the newest message of each conversation").
     */
    @Query(value = """
            SELECT c.id AS id, c.type AS type, c.title AS title, c.last_message_at AS lastMessageAt,
                   lm.content AS lastMessage, lm.sender_id AS lastSenderId,
                   (SELECT count(*) FROM messages m
                     WHERE m.conversation_id = c.id AND m.sender_id <> :me
                       AND m.id > COALESCE(me.last_read_message_id, 0)) AS unreadCount
            FROM conversation_members me
            JOIN conversations c ON c.id = me.conversation_id
            LEFT JOIN LATERAL (SELECT m.content, m.sender_id FROM messages m
                               WHERE m.conversation_id = c.id ORDER BY m.id DESC LIMIT 1) lm ON true
            WHERE me.user_id = :me
            ORDER BY COALESCE(c.last_message_at, c.created_at) DESC, c.id DESC
            """, nativeQuery = true)
    List<ConversationRow> findMine(@Param("me") Long me);

    /** One row of {@link #findMine}; Spring fills it from the SQL column aliases. */
    interface ConversationRow {
        Long getId();
        String getType();
        String getTitle();
        Instant getLastMessageAt();
        String getLastMessage();
        Long getLastSenderId();
        Long getUnreadCount();
    }
}
