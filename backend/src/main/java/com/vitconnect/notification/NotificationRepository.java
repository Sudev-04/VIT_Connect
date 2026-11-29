package com.vitconnect.notification;

import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface NotificationRepository extends JpaRepository<Notification, Long> {

    @Query(value = "select n from Notification n left join fetch n.actor where n.recipientId = :recipientId",
            countQuery = "select count(n) from Notification n where n.recipientId = :recipientId")
    Page<Notification> findForRecipient(@Param("recipientId") Long recipientId, Pageable pageable);

    /** Served by the partial index idx_notifications_unread. */
    long countByRecipientIdAndReadAtIsNull(Long recipientId);

    @Modifying
    @Query("""
            update Notification n set n.readAt = current_timestamp
            where n.id = :id and n.recipientId = :recipientId and n.readAt is null
            """)
    int markRead(@Param("id") Long id, @Param("recipientId") Long recipientId);

    @Modifying
    @Query("update Notification n set n.readAt = current_timestamp where n.recipientId = :recipientId and n.readAt is null")
    int markAllRead(@Param("recipientId") Long recipientId);
}
