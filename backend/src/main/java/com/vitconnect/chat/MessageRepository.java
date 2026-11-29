package com.vitconnect.chat;

import java.util.List;

import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface MessageRepository extends JpaRepository<Message, Long> {

    /** History, newest first. Pass the oldest id you have as "before" to load older messages. */
    @Query("""
            select m from Message m join fetch m.sender
            where m.conversationId = :conversationId and (:before is null or m.id < :before)
            order by m.id desc
            """)
    List<Message> findHistory(@Param("conversationId") Long conversationId, @Param("before") Long before,
            Pageable pageable);
}
