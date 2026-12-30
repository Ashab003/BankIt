package com.project.BankIt_backend.fraud_detection.dto;

import com.project.BankIt_backend.common.enums.FraudStatus;
import jakarta.validation.constraints.NotNull;
import lombok.Data;

@Data
public class UpdateFraudStatusDTO {

    @NotNull(message = "Status is required")
    private FraudStatus status;
}
