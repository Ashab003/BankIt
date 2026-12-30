package com.project.BankIt_backend.fraud_detection.dto;

import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.common.enums.FraudSeverity;
import com.project.BankIt_backend.common.enums.FraudStatus;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class FraudAlertResponseDTO {
    private Long alertId;
    private FraudRule rule;
    private FraudSeverity severity;
    private FraudStatus status;
    private String description;
    private LocalDateTime createdAt;
    private Long transactionId;
    private BigDecimal amount;
    private String senderName;
    private String senderAccountNumber;
    private String receiverName;
    private String receiverAccountNumber;
}
