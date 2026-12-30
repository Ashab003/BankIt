package com.project.BankIt_backend.internalapi.dto;

import com.fasterxml.jackson.annotation.JsonFormat;
import com.fasterxml.jackson.databind.PropertyNamingStrategies;
import com.fasterxml.jackson.databind.annotation.JsonNaming;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.util.List;

@JsonNaming(PropertyNamingStrategies.SnakeCaseStrategy.class)
public record AssistantSummaryDTO(
        LocalDate fromDate,
        LocalDate toDate,
        long transactionCount,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalSent,
        @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal totalReceived,
        List<RecipientTotal> topRecipients,
        List<CategoryTotal> sentByCategory
) {

    public record RecipientTotal(
            String counterparty,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount
    ) {
    }

    public record CategoryTotal(
            String category,
            @JsonFormat(shape = JsonFormat.Shape.STRING) BigDecimal amount
    ) {
    }
}
