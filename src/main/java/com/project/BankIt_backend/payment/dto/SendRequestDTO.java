package com.project.BankIt_backend.payment.dto;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.Size;
import lombok.Data;

import java.math.BigDecimal;

@Data
public class SendRequestDTO {

        @NotBlank(message = "Recipient is required")
        private String recipientIdentifier;

        private BigDecimal amount;

        @Size(max = 255, message = "Note can be at most 255 characters")
        private String note;

}
