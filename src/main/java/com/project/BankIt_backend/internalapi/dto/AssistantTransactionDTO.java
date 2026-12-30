package com.project.BankIt_backend.internalapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AssistantTransactionDTO(
        Long transactionId,
        LocalDateTime date,
        Direction direction,
        String type,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        String counterparty, //the name of the other person, without email or account number
        String description,
        String status,
        String category //only on money sent, the receiver must not see what the sender chose
) {
}
