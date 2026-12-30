package com.project.BankIt_backend.assistant;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

//says which customer a conversation belongs to.
//the messages are not here, only the AI service keeps them, so there is one copy to delete
@Entity
@Getter
@Setter
@NoArgsConstructor
@AllArgsConstructor
@Table(name = "AI_CONVERSATION")
public class AssistantConversation {

    //a random UUID as text
    @Id
    @Column(name = "CONVERSATION_ID", length = 36)
    private String conversationId;

    @Column(name = "USERID", nullable = false)
    private Long userId;

    @Column(name = "CREATED_AT", nullable = false)
    private LocalDateTime createdAt;

    @Column(name = "LAST_USED_AT", nullable = false)
    private LocalDateTime lastUsedAt;
}
