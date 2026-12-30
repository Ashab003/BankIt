package com.project.BankIt_backend.fraud_detection.dto;

import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.util.List;

@Data
@AllArgsConstructor
@NoArgsConstructor
public class PaginatedFraudAlertResponseDTO {
    private List<FraudAlertResponseDTO> alerts;
    private int currentPage;
    private int totalPages;
    private boolean hasNext;
    private long totalRecords;
}
