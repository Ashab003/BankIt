package com.project.BankIt_backend.payment.dto;

import com.project.BankIt_backend.common.enums.TransactionCategory;
import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class TransferRequestDTO {

    @NotBlank(message = "Recipient is required")
    private String recipientIdentifier;

    private BigDecimal amount;

    @Size(max = 255, message = "Description can be at most 255 characters")
    private String description;

    //optional, helps the sender to see later what the money was spent on
    private TransactionCategory category;
}