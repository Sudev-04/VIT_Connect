package com.vitconnect.chat;

import java.security.Principal;

import org.springframework.messaging.handler.annotation.MessageExceptionHandler;
import org.springframework.messaging.handler.annotation.MessageMapping;
import org.springframework.messaging.handler.annotation.Payload;
import org.springframework.messaging.simp.annotation.SendToUser;
import org.springframework.stereotype.Controller;

import com.vitconnect.chat.ChatDtos.ChatError;
import com.vitconnect.chat.ChatDtos.SendMessageRequest;
import com.vitconnect.common.error.ApiException;

/**
 * Handles STOMP messages the app sends over the WebSocket.
 * The app SENDs {"conversationId": 5, "content": "hi"} to /app/chat.send.
 */
@Controller
public class ChatWebSocketController {

    private final ChatService chat;

    public ChatWebSocketController(ChatService chat) {
        this.chat = chat;
    }

    @MessageMapping("/chat.send")
    public void send(@Payload SendMessageRequest request, Principal principal) {
        chat.send(Long.valueOf(principal.getName()), request.conversationId(), request.content());
    }

    /** Rejected messages (not a member, empty text...) are reported back privately to the sender only. */
    @MessageExceptionHandler(ApiException.class)
    @SendToUser(destinations = "/queue/errors", broadcast = false)
    public ChatError handle(ApiException ex) {
        return new ChatError(ex.getStatus().value(), ex.getMessage());
    }
}
