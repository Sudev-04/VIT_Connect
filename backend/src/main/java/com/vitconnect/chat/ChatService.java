package com.vitconnect.chat;

import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.chat.ChatDtos.ConversationResponse;
import com.vitconnect.chat.ChatDtos.MessageResponse;
import com.vitconnect.chat.ChatDtos.MessageSentEvent;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.connection.ConnectionRepository;
import com.vitconnect.connection.ConnectionStatus;
import com.vitconnect.user.AuthorSummary;
import com.vitconnect.user.UserRepository;

@Service
public class ChatService {

    static final int MAX_MESSAGE_LENGTH = 2000;
    private static final int MAX_PAGE_SIZE = 100;

    private final ConversationRepository conversations;
    private final ConversationMemberRepository members;
    private final MessageRepository messages;
    private final ConnectionRepository connections;
    private final UserRepository users;
    private final ApplicationEventPublisher events;

    public ChatService(ConversationRepository conversations, ConversationMemberRepository members,
            MessageRepository messages, ConnectionRepository connections, UserRepository users,
            ApplicationEventPublisher events) {
        this.conversations = conversations;
        this.members = members;
        this.messages = messages;
        this.connections = connections;
        this.users = users;
        this.events = events;
    }

    /** Opens the 1:1 chat with a connection, creating it the first time. Only connections can message. */
    @Transactional
    public ConversationResponse openDirect(Long me, Long otherId) {
        if (me.equals(otherId)) {
            throw ApiException.badRequest("You can't message yourself");
        }
        if (!users.existsById(otherId)) {
            throw ApiException.notFound("User not found");
        }
        requireConnected(me, otherId);
        Conversation conversation = conversations.findByDirectKey(Conversation.directKey(me, otherId))
                .orElseGet(() -> create(Conversation.direct(me, otherId), Set.of(me, otherId)));
        return describe(me, conversation.getId());
    }

    /** A group chat with some of my connections (e.g. the team I formed through a team request). */
    @Transactional
    public ConversationResponse createGroup(Long me, String title, List<Long> memberIds) {
        Set<Long> memberSet = new LinkedHashSet<>(memberIds);
        memberSet.remove(me);
        if (memberSet.isEmpty()) {
            throw ApiException.badRequest("Add at least one other member");
        }
        Set<Long> connected = Set.copyOf(connections.findConnectedUserIds(me));
        List<Long> notConnected = memberSet.stream().filter(id -> !connected.contains(id)).toList();
        if (!notConnected.isEmpty()) {
            throw ApiException.badRequest("You can only add your connections to a group: " + notConnected);
        }
        memberSet.add(me);
        Conversation group = create(Conversation.group(title.trim(), me), memberSet);
        return describe(me, group.getId());
    }

    @Transactional(readOnly = true)
    public List<ConversationResponse> myConversations(Long me) {
        var rows = conversations.findMine(me);
        if (rows.isEmpty()) {
            return List.of();
        }
        Map<Long, List<AuthorSummary>> membersByConversation = membersOf(
                rows.stream().map(ConversationRepository.ConversationRow::getId).toList());
        return rows.stream().map(r -> toResponse(me, r, membersByConversation.get(r.getId()))).toList();
    }

    @Transactional(readOnly = true)
    public List<MessageResponse> history(Long me, Long conversationId, Long before, int limit) {
        requireMember(me, conversationId);
        return messages.findHistory(conversationId, before, PageRequest.of(0, Math.clamp(limit, 1, MAX_PAGE_SIZE)))
                .stream().map(MessageResponse::from).toList();
    }

    /**
     * Saves a message. It's pushed to the members' WebSockets by ChatRealtimeListener only after the
     * transaction commits, so nobody ever receives a message that then fails to save.
     */
    @Transactional
    public MessageResponse send(Long me, Long conversationId, String content) {
        if (conversationId == null) {
            throw ApiException.badRequest("conversationId is required");
        }
        String text = content == null ? "" : content.strip();
        if (text.isEmpty() || text.length() > MAX_MESSAGE_LENGTH) {
            throw ApiException.badRequest("A message must be 1 to " + MAX_MESSAGE_LENGTH + " characters");
        }
        requireMember(me, conversationId);
        Message message = messages.save(new Message(conversationId, users.getReferenceById(me), text));
        conversations.getReferenceById(conversationId).touch(message.getCreatedAt());
        MessageResponse response = MessageResponse.from(message);
        events.publishEvent(new MessageSentEvent(response, members.findUserIds(conversationId)));
        return response;
    }

    @Transactional
    public void markRead(Long me, Long conversationId, Long messageId) {
        ConversationMember member = members.findByConversationIdAndUserId(conversationId, me)
                .orElseThrow(ChatService::notFound);
        member.markReadUpTo(messageId);
    }

    private Conversation create(Conversation conversation, Set<Long> memberIds) {
        Conversation saved = conversations.save(conversation);
        memberIds.forEach(id -> members.save(new ConversationMember(saved.getId(), users.getReferenceById(id))));
        return saved;
    }

    private ConversationResponse describe(Long me, Long conversationId) {
        members.flush();
        return myConversations(me).stream().filter(c -> c.id().equals(conversationId)).findFirst()
                .orElseThrow(ChatService::notFound);
    }

    private Map<Long, List<AuthorSummary>> membersOf(List<Long> conversationIds) {
        return members.findWithUsers(conversationIds).stream()
                .collect(Collectors.groupingBy(ConversationMember::getConversationId,
                        Collectors.mapping(m -> AuthorSummary.from(m.getUser()),
                                Collectors.collectingAndThen(Collectors.toList(), list -> list.stream()
                                        .sorted(Comparator.comparing(AuthorSummary::fullName)).toList()))));
    }

    private static ConversationResponse toResponse(Long me, ConversationRepository.ConversationRow r,
            List<AuthorSummary> memberList) {
        Conversation.Type type = Conversation.Type.valueOf(r.getType());
        String title = type == Conversation.Type.GROUP ? r.getTitle()
                : memberList.stream().filter(m -> !m.id().equals(me)).map(AuthorSummary::fullName)
                        .findFirst().orElse("Chat");
        return new ConversationResponse(r.getId(), type, title, memberList, r.getLastMessage(), r.getLastSenderId(),
                r.getLastMessageAt(), r.getUnreadCount());
    }

    private void requireConnected(Long me, Long otherId) {
        boolean connected = connections.findBetween(me, otherId)
                .map(c -> c.getStatus() == ConnectionStatus.ACCEPTED).orElse(false);
        if (!connected) {
            throw ApiException.forbidden("You can only message your connections");
        }
    }

    /** Non-members get "not found", so conversation ids can't be probed. */
    private void requireMember(Long me, Long conversationId) {
        if (!members.existsByConversationIdAndUserId(conversationId, me)) {
            throw notFound();
        }
    }

    private static ApiException notFound() {
        return ApiException.notFound("Conversation not found");
    }
}
