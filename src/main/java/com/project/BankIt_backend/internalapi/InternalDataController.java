package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.internalapi.dto.*;
import com.project.BankIt_backend.user.User;
import io.swagger.v3.oas.annotations.Hidden;
import lombok.RequiredArgsConstructor;
import org.springframework.security.core.annotation.AuthenticationPrincipal;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

//only for the AI service. The user comes from the token, no endpoint accepts a user id
@RestController
@RequestMapping("/internal/ai")
@Hidden //not shown in Swagger
@RequiredArgsConstructor
public class InternalDataController {

    private final InternalDataService internalDataService;

    @GetMapping("/accounts")
    public List<AssistantAccountDTO> accounts(@AuthenticationPrincipal User user) {
        return internalDataService.getAccounts(user.getUserId());
    }

    @GetMapping("/transactions")
    public List<AssistantTransactionDTO> transactions(
            @AuthenticationPrincipal User user,
            @ModelAttribute TransactionFilter filter) {
        return internalDataService.findTransactions(user.getUserId(), filter);
    }

    @GetMapping("/transactions/summary")
    public AssistantSummaryDTO summary(
            @AuthenticationPrincipal User user,
            @RequestParam LocalDate fromDate,
            @RequestParam LocalDate toDate) {
        return internalDataService.getSummary(user.getUserId(), fromDate, toDate);
    }

    @GetMapping("/fraud-alerts")
    public List<AssistantFraudAlertDTO> fraudAlerts(
            @AuthenticationPrincipal User user,
            @RequestParam(required = false) Integer limit) {
        return internalDataService.getFraudAlerts(user.getUserId(), limit);
    }
}
