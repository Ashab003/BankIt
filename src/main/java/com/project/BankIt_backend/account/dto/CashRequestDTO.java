package com.project.BankIt_backend.account.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

//used for both deposit and withdraw
@Data
public class CashRequestDTO {

    @NotBlank(message = "Account number is required")
    private String accountNumber;

    private BigDecimal amount;

    @Size(max = 255, message = "Description can be at most 255 characters")
    private String description;
}
