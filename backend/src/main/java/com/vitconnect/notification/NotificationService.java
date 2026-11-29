package com.vitconnect.notification;

import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.messaging.simp.SimpMessagingTemplate;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.vitconnect.common.PageResponse;
import com.vitconnect.common.error.ApiException;
import com.vitconnect.user.User;
import com.vitconnect.user.UserRepository;

@Service
public class NotificationService {

    static final String NOTIFICATIONS_QUEUE = "/queue/notifications";
    private static final int MAX_PAGE_SIZE = 50;

    private final NotificationRepository notifications;
    private final UserRepository users;
    private final SimpMessagingTemplate messaging;

    public NotificationService(NotificationRepository notifications, UserRepository users,
            SimpMessagingTemplate messaging) {
        this.notifications = notifications;
        this.users = users;
        this.messaging = messaging;
    }

    /**
     * Saves a notification and pushes it to the recipient's open WebSocket connections.
     * Runs on the notification thread pool (see NotificationListener), in its own transaction.
     *
     * @param template message text with one %s for the actor's name, e.g. "%s liked your post"
     */
    @Transactional
    public NotificationResponse create(Long recipientId, Notification.Type type, Long actorId, Long postId,
            Long connectionId, String template) {
        User actor = users.findById(actorId).orElseThrow(() -> ApiException.notFound("User not found"));
        Notification saved = notifications.save(new Notification(recipientId, type, actor, postId, connectionId,
                template.formatted(actor.getFullName())));
        NotificationResponse response = NotificationResponse.from(saved);
        // Sent to the in-memory broker right away; if the app isn't connected it simply sees it in the list later.
        messaging.convertAndSendToUser(String.valueOf(recipientId), NOTIFICATIONS_QUEUE, response);
        return response;
    }

    @Transactional(readOnly = true)
    public PageResponse<NotificationResponse> list(Long me, int page, int size) {
        var pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("id").descending());
        return PageResponse.from(notifications.findForRecipient(me, pageable), NotificationResponse::from);
    }

    @Transactional(readOnly = true)
    public long unreadCount(Long me) {
        return notifications.countByRecipientIdAndReadAtIsNull(me);
    }

    @Transactional
    public void markRead(Long me, Long notificationId) {
        if (notifications.markRead(notificationId, me) == 0 && notifications.findById(notificationId)
                .filter(n -> n.getRecipientId().equals(me)).isEmpty()) {
            throw ApiException.notFound("Notification not found");
        }
    }

    @Transactional
    public void markAllRead(Long me) {
        notifications.markAllRead(me);
    }
}
