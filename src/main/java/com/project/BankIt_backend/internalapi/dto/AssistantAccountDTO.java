package com.project.BankIt_backend.internalapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;

//amounts are sent as text, so no digit is lost on the way to Python
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AssistantAccountDTO(
        String accountEnding, //only the last 4 digits, never the whole number
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal balance,
        String currency,
        String status
) {
}
