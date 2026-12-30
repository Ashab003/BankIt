package com.project.BankIt_backend.internalapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;
import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.common.enums.FraudSeverity;
import com.project.BankIt_backend.common.enums.FraudStatus;

import java.math.BigDecimal;
import java.time.LocalDateTime;

//the description of the alert is left out on purpose, it contains the exact limits of the rules
@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AssistantFraudAlertDTO(
        Long alertId,
        Long transactionId,
        LocalDateTime transactionDate,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount,
        String recipient,
        FraudRule rule,
        String explanation,
        FraudSeverity severity,
        FraudStatus status
) {
}
