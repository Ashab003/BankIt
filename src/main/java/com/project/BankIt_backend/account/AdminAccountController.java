package com.project.BankIt_backend.account;

import com.project.BankIt_backend.account.dto.AdminAccountResponseDTO;
import com.project.BankIt_backend.account.dto.CashRequestDTO;
import com.project.BankIt_backend.payment.PaymentService;
import com.project.BankIt_backend.payment.dto.TransactionResponseDTO;
import com.project.BankIt_backend.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;

//everything here is only for admins
@RestController
@RequestMapping("/api/admin/accounts")
@PreAuthorize("hasAuthority('ADMIN')")
@RequiredArgsConstructor
public class AdminAccountController {

    private final AccountService accountService;
    private final PaymentService paymentService;
    private final UserService userService;

    @GetMapping
    public List<AdminAccountResponseDTO> getAllAccounts() {
        return accountService.getAllAccounts();
    }

    @PostMapping("/deposit")
    public TransactionResponseDTO deposit(
            @Valid @RequestBody CashRequestDTO dto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return paymentService.deposit(dto, idempotencyKey);
    }

    @PostMapping("/withdraw")
    public TransactionResponseDTO withdraw(
            @Valid @RequestBody CashRequestDTO dto,
            @RequestHeader(value = "Idempotency-Key", required = false) String idempotencyKey) {
        return paymentService.withdraw(dto, idempotencyKey);
    }

    @PostMapping("/{accountNumber}/freeze")
    public AdminAccountResponseDTO freeze(@PathVariable String accountNumber) {
        return accountService.freezeAccount(accountNumber, userService.getCurrentUser());
    }

    @PostMapping("/{accountNumber}/unfreeze")
    public AdminAccountResponseDTO unfreeze(@PathVariable String accountNumber) {
        return accountService.unfreezeAccount(accountNumber, userService.getCurrentUser());
    }
}
