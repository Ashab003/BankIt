package com.project.BankIt_backend.payment;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.databind.exc.InvalidFormatException;
import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.account.AccountService;
import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.notification.NotificationService;
import com.project.BankIt_backend.payment.dto.TransferRequestDTO;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.transaction.TransactionRepository;
import com.project.BankIt_backend.transaction.TransactionService;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.InjectMocks;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.context.ApplicationEventPublisher;

import java.math.BigDecimal;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.lenient;

@ExtendWith(MockitoExtension.class)
class TransferCategoryTest {

    @Mock
    private AccountRepository accountRepository;
    @Mock
    private TransactionRepository transactionRepository;
    @Mock
    private AuditLogService auditLogService;
    @Mock
    private UserService userService;
    @Mock
    private PaymentRequestRepository paymentRequestRepository;
    @Mock
    private TransferKeyRepository transferKeyRepository;
    @Mock
    private AccountService accountService;
    @Mock
    private TransactionService transactionService;
    @Mock
    private NotificationService notificationService;
    @Mock
    private ApplicationEventPublisher applicationEventPublisher;
    @InjectMocks
    private PaymentService paymentService;

    private final ObjectMapper json = new ObjectMapper();
    private final Transaction saved = new Transaction();
    private Account sender;
    private Account receiver;

    @BeforeEach
    void twoCustomers() {
        sender = account(1L);
        receiver = account(2L);
        lenient().when(userService.getCurrentUser()).thenReturn(sender.getUser());
        lenient().when(userService.getUserByPhoneNumberOrEmail("ravi@example.com")).thenReturn(receiver.getUser());
        lenient().when(transactionService.saveTransaction(any(), any(), any(), any())).thenReturn(saved);
    }

    private Account account(long id) {
        User user = new User();
        user.setUserId(id);
        Account account = new Account();
        account.setAccountId(id);
        account.setUser(user);
        account.setStatus("ACTIVE");
        account.setBalance(new BigDecimal("100"));
        lenient().when(accountService.getUserAccount(user)).thenReturn(account);
        return account;
    }

    //like the website sends it
    private TransferRequestDTO request(String category) throws Exception {
        return json.readValue(
                "{\"recipientIdentifier\":\"ravi@example.com\",\"amount\":\"10\"" + category + "}",
                TransferRequestDTO.class);
    }

    @Test
    void theChosenCategoryIsSavedWithTheTransfer() throws Exception {
        paymentService.transferMoney(request(",\"category\":\"FOOD\""), null);

        assertThat(saved.getCategory()).isEqualTo("FOOD");
        assertThat(sender.getBalance()).isEqualByComparingTo("90");
        assertThat(receiver.getBalance()).isEqualByComparingTo("110");
    }

    @Test
    void aTransferWithoutACategoryStillWorks() throws Exception {
        paymentService.transferMoney(request(""), null);
        assertThat(saved.getCategory()).isNull();

        paymentService.transferMoney(request(",\"category\":null"), null);
        assertThat(saved.getCategory()).isNull();
    }

    @Test
    void anUnknownCategoryIsRefused() {
        assertThatThrownBy(() -> request(",\"category\":\"GAMBLING\""))
                .isInstanceOf(InvalidFormatException.class);
    }
}
