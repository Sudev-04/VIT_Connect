package com.vitconnect.chat;

import java.util.List;

import org.springframework.http.HttpStatus;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.ResponseStatus;
import org.springframework.web.bind.annotation.RestController;

import com.vitconnect.auth.AuthUser;
import com.vitconnect.chat.ChatDtos.ConversationResponse;
import com.vitconnect.chat.ChatDtos.CreateGroupRequest;
import com.vitconnect.chat.ChatDtos.MarkReadRequest;
import com.vitconnect.chat.ChatDtos.MessageResponse;
import com.vitconnect.chat.ChatDtos.SendMessageRequest;

import io.swagger.v3.oas.annotations.Operation;
import io.swagger.v3.oas.annotations.tags.Tag;
import jakarta.validation.Valid;

/**
 * Chat over REST: opening chats, history and read receipts. Live messages normally go over the
 * WebSocket (see ChatWebSocketController); POST .../messages is the same action over HTTP.
 */
@RestController
@RequestMapping("/api/conversations")
@Tag(name = "Chat", description = "1:1 and group chats (live delivery over WebSocket /ws)")
public class ChatController {

    private final ChatService chat;

    public ChatController(ChatService chat) {
        this.chat = chat;
    }

    @GetMapping
    @Operation(summary = "My chats, most recent first, with last message and unread count")
    public List<ConversationResponse> mine(@AuthenticationPrincipal AuthUser me) {
        return chat.myConversations(me.id());
    }

    @PostMapping("/direct/{userId}")
    @Operation(summary = "Open (or create) my 1:1 chat with a connection")
    public ConversationResponse openDirect(@AuthenticationPrincipal AuthUser me, @PathVariable Long userId) {
        return chat.openDirect(me.id(), userId);
    }

    @PostMapping("/groups")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Create a group chat with some of my connections")
    public ConversationResponse createGroup(@AuthenticationPrincipal AuthUser me,
            @Valid @RequestBody CreateGroupRequest request) {
        return chat.createGroup(me.id(), request.title(), request.memberIds());
    }

    @GetMapping("/{conversationId}/messages")
    @Operation(summary = "Message history, newest first; pass ?before=<oldest id> for older messages")
    public List<MessageResponse> history(@AuthenticationPrincipal AuthUser me, @PathVariable Long conversationId,
            @RequestParam(required = false) Long before,
            @RequestParam(defaultValue = "30") int limit) {
        return chat.history(me.id(), conversationId, before, limit);
    }

    @PostMapping("/{conversationId}/messages")
    @ResponseStatus(HttpStatus.CREATED)
    @Operation(summary = "Send a message over HTTP (members also receive it live over WebSocket)")
    public MessageResponse send(@AuthenticationPrincipal AuthUser me, @PathVariable Long conversationId,
            @Valid @RequestBody SendMessageRequest request) {
        return chat.send(me.id(), conversationId, request.content());
    }

    @PostMapping("/{conversationId}/read")
    @ResponseStatus(HttpStatus.NO_CONTENT)
    @Operation(summary = "Mark messages up to this id as read")
    public void markRead(@AuthenticationPrincipal AuthUser me, @PathVariable Long conversationId,
            @Valid @RequestBody MarkReadRequest request) {
        chat.markRead(me.id(), conversationId, request.messageId());
    }
}
