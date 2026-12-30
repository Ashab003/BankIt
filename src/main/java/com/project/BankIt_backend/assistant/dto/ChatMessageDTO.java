package com.project.BankIt_backend.assistant.dto;

//role is "user" or "assistant"
public record ChatMessageDTO(String role, String text) {
}
