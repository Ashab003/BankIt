package com.project.BankIt_backend.account;

import com.project.BankIt_backend.account.dto.BalanceResponseDTO;
import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.common.enums.AuditAction;
import com.project.BankIt_backend.common.exception.AccountNotFoundException;
import com.project.BankIt_backend.user.UserRepository;
import com.project.BankIt_backend.user.UserService;
import jakarta.persistence.EntityManager;
import jakarta.persistence.LockModeType;
import jakarta.persistence.PersistenceContext;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.cache.annotation.Cacheable;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.security.SecureRandom;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Service
public class AccountService {

    private static final SecureRandom RANDOM = new SecureRandom();

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private UserRepository userRepository;

    @Autowired
    private AuditLogService auditLogService;
    @Autowired
    private UserService userService;

    @PersistenceContext
    private EntityManager entityManager;



    public Account createAccount(User user){
        Account account = new Account();
        account.setAccountNo(generateAccountNumber());
        account.setBalance(BigDecimal.ZERO);
        account.setUser(user);
        account.setCreatedAt(LocalDateTime.now());
        account.setCurrency("INR");
        account.setStatus("ACTIVE");


        auditLogService.logAction(
                user,
                AuditAction.ACCOUNT_CREATED,
                LocalDateTime.now(),
                "Bank account created with account number: " + account.getAccountNo()
        );
        return account;
    }

    public String generateAccountNumber(){

        String accountNo;

        //try again if some other account already has this number
        do {
            accountNo = String.valueOf(RANDOM.nextLong(1_000_000_000L, 10_000_000_000L));
        } while (accountRepository.existsByAccountNo(accountNo));

        return accountNo;
    }

    public Optional<Account> getDetails(String accountNo){
        return Optional.of(
                accountRepository.findByAccountNo(accountNo)
                        .orElseThrow(
                                () -> new AccountNotFoundException("Account with this Id not found")
                        )
        );
    }

    @Cacheable(
            value = "balance",
            key = "#userId"
    )
    public BalanceResponseDTO getBalance(Long userId) {

        System.out.println("BALANCE METHOD EXECUTED");

        List<Account> accounts =
                accountRepository.findByUser_UserId(userId);

        BigDecimal totalBalance = accounts.stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        return new BalanceResponseDTO(
                totalBalance
        );
    }

    public BigDecimal getCurrentBalance(String accountNo){
        Account account = accountRepository.findByAccountNo(accountNo)
                .orElseThrow(() -> new AccountNotFoundException("Account not found"));
        return account.getBalance();
    }

    //locks both accounts until the transaction ends, so two transfers can never use the same balance.
    //the lower id is always locked first, otherwise A->B and B->A could wait for each other forever
    public void lockAccounts(Account first, Account second) {

        boolean firstIsLower = first.getAccountId() < second.getAccountId();
        Account lower = firstIsLower ? first : second;
        Account higher = firstIsLower ? second : first;

        //refresh also reloads the latest balance from the database
        entityManager.refresh(lower, LockModeType.PESSIMISTIC_WRITE);
        entityManager.refresh(higher, LockModeType.PESSIMISTIC_WRITE);
    }

    public Account getUserAccount(User user) {

        return accountRepository
                .findByUser_UserId(user.getUserId())
                .stream()
                .findFirst()
                .orElseThrow(() ->
                        new AccountNotFoundException(
                                "Account not found"
                        ));
    }
}
