package com.project.BankIt_backend.fraud_detection;

import com.project.BankIt_backend.common.enums.FraudStatus;
import com.project.BankIt_backend.fraud_detection.dto.FraudAlertResponseDTO;
import com.project.BankIt_backend.fraud_detection.dto.PaginatedFraudAlertResponseDTO;
import com.project.BankIt_backend.fraud_detection.dto.UpdateFraudStatusDTO;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

@RestController
@RequestMapping("/api/admin/fraud-alerts")
@PreAuthorize("hasAuthority('ADMIN')")
@RequiredArgsConstructor
public class FraudAlertController {

    private final FraudAlertService fraudAlertService;

    @GetMapping
    public PaginatedFraudAlertResponseDTO getAlerts(
            @RequestParam(required = false) FraudStatus status,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "20") int size) {
        return fraudAlertService.getAlerts(status, page, size);
    }

    @PutMapping("/{alertId}/status")
    public FraudAlertResponseDTO updateStatus(
            @PathVariable Long alertId,
            @Valid @RequestBody UpdateFraudStatusDTO dto) {
        return fraudAlertService.updateStatus(alertId, dto.getStatus());
    }
}
