package com.project.BankIt_backend.assistant.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;

public record AssistantQuestionDTO(
        @NotBlank(message = "Enter a question")
        @Size(max = 1000, message = "A question can be at most 1000 characters")
        String message
) {
}
