package com.project.BankIt_backend.assistant;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

public interface AssistantConversationRepository extends JpaRepository<AssistantConversation, String> {

    //always together with the user id, so a conversation of someone else is never found
    Optional<AssistantConversation> findByConversationIdAndUserIdAndLastUsedAtAfter(
            String conversationId, Long userId, LocalDateTime time);

    List<AssistantConversation> findByUserIdAndLastUsedAtAfterOrderByLastUsedAtDesc(
            Long userId, LocalDateTime time);

    @Modifying
    @Transactional
    @Query("DELETE FROM AssistantConversation c WHERE c.userId = :userId AND c.lastUsedAt <= :time")
    void deleteExpired(@Param("userId") Long userId, @Param("time") LocalDateTime time);
}
