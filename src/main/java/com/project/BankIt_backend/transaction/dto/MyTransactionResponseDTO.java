package com.project.BankIt_backend.transaction.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.math.BigDecimal;
import java.time.LocalDateTime;
@Data
@AllArgsConstructor
@NoArgsConstructor
public class MyTransactionResponseDTO {
    private Long transactionId;
    private String receiverUsername;
    private BigDecimal amount;
    private LocalDateTime localDateTime;
    private String senderUsername;
    private String direction; //SENT or RECEIVED, for the logged in user
    private String transactionType; //TRANSFER, DEPOSIT or WITHDRAWAL
}
