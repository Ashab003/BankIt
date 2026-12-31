package com.project.BankIt_backend.demo;

import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.account.AccountService;
import com.project.BankIt_backend.audit.AuditLogService;
import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.config.DataInitializer;
import com.project.BankIt_backend.fraud_detection.FraudAlert;
import com.project.BankIt_backend.fraud_detection.FraudAlertRepository;
import com.project.BankIt_backend.fraud_detection.FraudDetectionService;
import com.project.BankIt_backend.notification.NotificationService;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.transaction.TransactionRepository;
import com.project.BankIt_backend.user.Role;
import com.project.BankIt_backend.user.RoleRepository;
import com.project.BankIt_backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.ValueSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.core.annotation.OrderUtils;
import org.springframework.security.crypto.bcrypt.BCryptPasswordEncoder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DB_PASSWORD=unused",
        "MAIL_PASSWORD=unused",
        "JWT_SECRET=unused",
        "application.demo.enabled=true",
        "application.demo.password=demo-password"
})
@Import({DemoDataCreator.class, AccountService.class, FraudDetectionService.class, BCryptPasswordEncoder.class})
class DemoDataCreatorTest {

    @Autowired
    private DemoDataCreator creator;
    @Autowired
    private AccountService accountService;
    @Autowired
    private RoleRepository roleRepository;
    @Autowired
    private UserRepository userRepository;
    @Autowired
    private AccountRepository accountRepository;
    @Autowired
    private TransactionRepository transactionRepository;
    @Autowired
    private FraudAlertRepository fraudAlertRepository;
    @Autowired
    private PasswordEncoder passwordEncoder;
    @MockitoBean
    private AuditLogService auditLogService;
    @MockitoBean
    private NotificationService notificationService;

    @BeforeEach
    void createWhatEveryDatabaseHas() {
        if (roleRepository.findByRoleName("CUSTOMER").isEmpty()) {
            Role role = new Role();
            role.setRoleName("CUSTOMER");
            roleRepository.save(role);
        }
        accountService.createBankAccountIfMissing();
    }

    //also on the first and last day of a month, and in a short month
    @ParameterizedTest
    @ValueSource(strings = {"2026-12-30T21:00", "2026-03-01T00:30", "2027-02-28T12:00", "2026-07-31T23:59"})
    void everyBalanceMatchesItsTransactions(String now) {
        creator.createIfMissing(LocalDateTime.parse(now));

        List<Transaction> all = transactionRepository.findAll();
        assertThat(all).extracting(Transaction::getTransactionType)
                .contains("TRANSFER", "DEPOSIT", "WITHDRAWAL");
        assertThat(all).hasSizeGreaterThan(150)
                .allMatch(t -> t.getTransactionDate().isBefore(LocalDateTime.parse(now)));

        for (Account account : accountRepository.findAll()) {
            BigDecimal expected = account.getUser().getUsername().equals("demo_nimbus")
                    ? DemoDataCreator.EMPLOYER_CAPITAL
                    : BigDecimal.ZERO;
            for (Transaction t : all) {
                if (t.getReceiverAccount().equals(account)) expected = expected.add(t.getAmount());
                if (t.getSenderAccount().equals(account)) expected = expected.subtract(t.getAmount());
            }
            assertThat(account.getBalance()).isEqualByComparingTo(expected);
            //the Oracle database refuses a negative balance, also for the bank's own account
            assertThat(account.getBalance()).isNotNegative();
        }
    }

    @Test
    void theRealFraudRulesFindTheSuspiciousTransfers() {
        creator.createIfMissing(LocalDateTime.parse("2026-12-30T21:00"));

        assertThat(fraudAlertRepository.findAll())
                .filteredOn(a -> a.getTransaction().getSenderAccount().getUser().getUsername().equals("demo_kavya"))
                .extracting(FraudAlert::getRuleTriggered)
                .contains(FraudRule.HIGH_VALUE_TRANSACTION, FraudRule.RAPID_TRANSFERS);
    }

    @Test
    void customersCanLogInAndCompaniesCannot() {
        creator.createIfMissing(LocalDateTime.now());

        assertThat(passwordEncoder.matches("demo-password",
                userRepository.findByUsername("demo_asha").orElseThrow().getPassword())).isTrue();
        assertThat(passwordEncoder.matches("demo-password",
                userRepository.findByUsername("demo_nimbus").orElseThrow().getPassword())).isFalse();
    }

    @Test
    void aSecondStartCreatesNothing() {
        creator.createIfMissing(LocalDateTime.now());
        long users = userRepository.count();
        long transactions = transactionRepository.count();

        creator.createIfMissing(LocalDateTime.now());

        assertThat(userRepository.count()).isEqualTo(users);
        assertThat(transactionRepository.count()).isEqualTo(transactions);
    }

    //on a new database the roles do not exist until DataInitializer has run
    @Test
    void runsAfterTheRolesWereCreated() {
        assertThat(OrderUtils.getOrder(DemoDataCreator.class))
                .isGreaterThan(OrderUtils.getOrder(DataInitializer.class));
    }
}
