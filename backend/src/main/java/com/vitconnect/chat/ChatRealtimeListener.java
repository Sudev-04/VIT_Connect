package com.vitconnect.chat;

import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.vitconnect.chat.ChatDtos.MessageSentEvent;

/**
 * Pushes each new message to every member's open WebSocket connections, only AFTER the message
 * has been committed to the database. Every member (including the sender, so their other devices
 * update) gets it on /user/queue/messages.
 */
@Component
public class ChatRealtimeListener {

    static final String MESSAGES_QUEUE = "/queue/messages";

    private final SimpMessagingTemplate messaging;

    public ChatRealtimeListener(SimpMessagingTemplate messaging) {
        this.messaging = messaging;
    }

    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onMessageSent(MessageSentEvent event) {
        for (Long memberId : event.memberIds()) {
            messaging.convertAndSendToUser(String.valueOf(memberId), MESSAGES_QUEUE, event.message());
        }
    }
}
