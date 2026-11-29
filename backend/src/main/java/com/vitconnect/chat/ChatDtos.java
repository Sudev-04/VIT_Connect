package com.vitconnect.chat;

import java.time.Instant;
import java.util.List;

import com.vitconnect.user.AuthorSummary;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotEmpty;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Size;

public final class ChatDtos {

    private ChatDtos() {
    }

    public record CreateGroupRequest(
            @NotBlank @Size(max = 100) String title,
            @NotEmpty @Size(max = 50, message = "at most 50 members") List<@NotNull Long> memberIds) {
    }

    /** Sent over WebSocket to /app/chat.send, or as the body of POST /api/conversations/{id}/messages. */
    public record SendMessageRequest(Long conversationId, @NotBlank @Size(max = 2000) String content) {
    }

    public record MarkReadRequest(@NotNull Long messageId) {
    }

    public record MessageResponse(Long id, Long conversationId, AuthorSummary sender, String content,
            Instant createdAt) {

        static MessageResponse from(Message m) {
            return new MessageResponse(m.getId(), m.getConversationId(), AuthorSummary.from(m.getSender()),
                    m.getContent(), m.getCreatedAt());
        }
    }

    /**
     * A conversation in "my chats". For DIRECT chats, title is the other student's name.
     */
    public record ConversationResponse(Long id, Conversation.Type type, String title, List<AuthorSummary> members,
            String lastMessage, Long lastSenderId, Instant lastMessageAt, long unreadCount) {
    }

    /** Sent to /user/queue/errors when a WebSocket message is rejected (e.g. not a member). */
    public record ChatError(int status, String message) {
    }

    /** Published after a message is saved; delivered to members once the transaction commits. */
    public record MessageSentEvent(MessageResponse message, List<Long> memberIds) {
    }
}
