package com.vitconnect.chat;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface ConversationMemberRepository extends JpaRepository<ConversationMember, ConversationMember.Key> {

    boolean existsByConversationIdAndUserId(Long conversationId, Long userId);

    Optional<ConversationMember> findByConversationIdAndUserId(Long conversationId, Long userId);

    @Query("select m.userId from ConversationMember m where m.conversationId = :conversationId")
    List<Long> findUserIds(@Param("conversationId") Long conversationId);

    @Query("select m from ConversationMember m join fetch m.user where m.conversationId in :ids")
    List<ConversationMember> findWithUsers(@Param("ids") Collection<Long> conversationIds);
}
