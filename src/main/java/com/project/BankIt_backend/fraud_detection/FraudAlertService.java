package com.project.BankIt_backend.fraud_detection;

import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.common.enums.AuditAction;
import com.project.BankIt_backend.common.enums.FraudStatus;
import com.project.BankIt_backend.common.exception.FraudAlertNotFoundException;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import com.project.BankIt_backend.fraud_detection.dto.FraudAlertResponseDTO;
import com.project.BankIt_backend.fraud_detection.dto.PaginatedFraudAlertResponseDTO;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.user.UserService;
import jakarta.transaction.Transactional;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;

import java.time.LocalDateTime;

//what admins can do with the alerts created by FraudDetectionService
@Service
@RequiredArgsConstructor
public class FraudAlertService {

    private final FraudAlertRepository fraudAlertRepository;
    private final AuditLogService auditLogService;
    private final UserService userService;

    //status is optional, without it alerts of every status are returned
    @Transactional
    public PaginatedFraudAlertResponseDTO getAlerts(FraudStatus status, int page, int size) {

        if (page < 0) {
            throw new InvalidRequestException("Page cannot be negative");
        }
        if (size < 1 || size > 100) {
            throw new InvalidRequestException("Size must be between 1 and 100");
        }

        Pageable newestFirst = PageRequest.of(page, size, Sort.by("alertId").descending());

        Page<FraudAlert> alerts = status == null
                ? fraudAlertRepository.findAllBy(newestFirst)
                : fraudAlertRepository.findAllByStatus(status, newestFirst);

        return new PaginatedFraudAlertResponseDTO(
                alerts.map(this::toResponse).getContent(),
                alerts.getNumber(),
                alerts.getTotalPages(),
                alerts.hasNext(),
                alerts.getTotalElements()
        );
    }

    @Transactional
    public FraudAlertResponseDTO updateStatus(Long alertId, FraudStatus newStatus) {

        FraudAlert alert = fraudAlertRepository.findById(alertId)
                .orElseThrow(() -> new FraudAlertNotFoundException("Fraud alert not found"));

        if (newStatus == FraudStatus.OPEN) {
            throw new InvalidRequestException("Status must be UNDER_REVIEW, RESOLVED or FALSE_POSITIVE");
        }

        FraudStatus oldStatus = alert.getStatus();
        alert.setStatus(newStatus);

        auditLogService.logAction(
                userService.getCurrentUser(),
                AuditAction.PROFILE_UPDATED,
                LocalDateTime.now(),
                "Fraud alert " + alertId + " changed from " + oldStatus + " to " + newStatus
        );

        return toResponse(alert);
    }

    private FraudAlertResponseDTO toResponse(FraudAlert alert) {

        Transaction transaction = alert.getTransaction();

        return new FraudAlertResponseDTO(
                alert.getAlertId(),
                alert.getRuleTriggered(),
                alert.getSeverity(),
                alert.getStatus(),
                alert.getDescription(),
                alert.getCreatedAt(),
                transaction.getTransactionId(),
                transaction.getAmount(),
                transaction.getSenderAccount().getUser().getFullName(),
                transaction.getSenderAccount().getAccountNo(),
                transaction.getReceiverAccount().getUser().getFullName(),
                transaction.getReceiverAccount().getAccountNo()
        );
    }
}
