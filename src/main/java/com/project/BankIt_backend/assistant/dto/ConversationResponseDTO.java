package com.project.BankIt_backend.assistant.dto;

import java.time.LocalDateTime;

public record ConversationResponseDTO(String conversationId, LocalDateTime createdAt, LocalDateTime lastUsedAt) {
}
