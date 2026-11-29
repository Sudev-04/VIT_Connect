package com.vitconnect.notification;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.scheduling.annotation.Async;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import com.vitconnect.comment.CommentDtos.PostCommentedEvent;
import com.vitconnect.common.config.AsyncConfig;
import com.vitconnect.connection.ConnectionEvents;
import com.vitconnect.post.PostSmallDtos.PostLikedEvent;

/**
 * Turns domain events into notifications.
 *
 * - AFTER_COMMIT: a notification is only created once the like/comment/request is safely saved.
 *   If that transaction rolls back, no notification is sent for something that never happened.
 * - @Async on the notification thread pool: the student's request has already returned by the time
 *   this runs, so notifications never add latency to liking, commenting or connecting.
 *
 * The modules that publish these events don't know this class exists (loose coupling).
 */
@Component
public class NotificationListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationListener.class);

    private final NotificationService notifications;

    public NotificationListener(NotificationService notifications) {
        this.notifications = notifications;
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onConnectionRequested(ConnectionEvents.Requested e) {
        log.debug("Notifying {} of connection request on {}", e.toUserId(), Thread.currentThread().getName());
        notifications.create(e.toUserId(), Notification.Type.CONNECTION_REQUEST, e.fromUserId(), null,
                e.connectionId(), "%s sent you a connection request");
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onConnectionAccepted(ConnectionEvents.Accepted e) {
        notifications.create(e.requesterId(), Notification.Type.CONNECTION_ACCEPTED, e.accepterId(), null,
                e.connectionId(), "%s accepted your connection request");
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPostLiked(PostLikedEvent e) {
        if (!e.likerId().equals(e.authorId())) { // no notification for liking your own post
            notifications.create(e.authorId(), Notification.Type.POST_LIKED, e.likerId(), e.postId(), null,
                    "%s liked your post");
        }
    }

    @Async(AsyncConfig.NOTIFICATION_EXECUTOR)
    @TransactionalEventListener(phase = TransactionPhase.AFTER_COMMIT)
    public void onPostCommented(PostCommentedEvent e) {
        if (!e.commenterId().equals(e.postAuthorId())) {
            notifications.create(e.postAuthorId(), Notification.Type.POST_COMMENTED, e.commenterId(), e.postId(),
                    null, "%s commented on your post");
        }
    }
}
