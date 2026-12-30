package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.common.enums.FraudSeverity;
import com.project.BankIt_backend.common.enums.FraudStatus;
import com.project.BankIt_backend.common.enums.TransactionCategory;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import com.project.BankIt_backend.fraud_detection.FraudAlert;
import com.project.BankIt_backend.internalapi.dto.*;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.user.User;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.EnumSource;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import org.springframework.boot.test.autoconfigure.orm.jpa.TestEntityManager;
import org.springframework.context.annotation.Import;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

//real queries on a temporary database in memory, Oracle is not needed
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DB_PASSWORD=unused",
        "MAIL_PASSWORD=unused",
        "JWT_SECRET=unused"
})
@Import(InternalDataService.class)
class InternalDataServiceTest {

    private static final LocalDate DAY = LocalDate.of(2026, 12, 15);
    private static final LocalDate FIRST = LocalDate.of(2026, 12, 1);
    private static final LocalDate LAST = LocalDate.of(2026, 12, 31);

    @Autowired
    private TestEntityManager database;
    @Autowired
    private InternalDataService service;

    private Account asha;
    private Account ravi;
    private Account meera;
    private Account bank;

    @BeforeEach
    void createCustomers() {
        asha = account("Asha", "1234567890", "ACTIVE");
        ravi = account("Ravi", "2222225555", "ACTIVE");
        meera = account("Meera", "3333336666", "ACTIVE");
        bank = account("BankIt Cash", "BANK-CASH", "SYSTEM");
    }

    @Test
    void accountShowsOnlyTheLastFourDigits() {
        assertThat(service.getAccounts(id(asha)))
                .containsExactly(new AssistantAccountDTO("7890", new BigDecimal("100.00"), "INR", "ACTIVE"));
    }

    @Test
    void customerNeverSeesTransactionsOfOthers() {
        Transaction mine = transaction(asha, ravi, "10", "TRANSFER", DAY);
        transaction(ravi, meera, "99", "TRANSFER", DAY);

        assertThat(ids(service.findTransactions(id(asha), noFilter())))
                .containsExactly(mine.getTransactionId());
        assertThat(service.getSummary(id(asha), FIRST, LAST).totalSent()).isEqualByComparingTo("10");
        assertThat(service.getSummary(id(asha), FIRST, LAST).transactionCount()).isEqualTo(1);
    }

    //the filters must narrow the customer's own data, never replace the check for the customer
    @Test
    void filtersDoNotOpenTheDataOfOthers() {
        transaction(ravi, meera, "99", "TRANSFER", DAY);

        for (Direction direction : Direction.values()) {
            TransactionFilter filter = new TransactionFilter(FIRST, LAST, new BigDecimal("1"), direction,
                    TransactionFilter.Type.TRANSFER, null, TransactionFilter.Sort.LARGEST, 20);
            assertThat(service.findTransactions(id(asha), filter)).isEmpty();
        }
    }

    @Test
    void directionAndNameDependOnWhoAsks() {
        transaction(asha, ravi, "10", "TRANSFER", DAY);

        AssistantTransactionDTO forSender = service.findTransactions(id(asha), noFilter()).getFirst();
        AssistantTransactionDTO forReceiver = service.findTransactions(id(ravi), noFilter()).getFirst();

        assertThat(forSender.direction()).isEqualTo(Direction.SENT);
        assertThat(forSender.counterparty()).isEqualTo("Ravi");
        assertThat(forReceiver.direction()).isEqualTo(Direction.RECEIVED);
        assertThat(forReceiver.counterparty()).isEqualTo("Asha");
    }

    @Test
    void sortsByNewestOrLargest() {
        Transaction oldLarge = transaction(asha, ravi, "500", "TRANSFER", DAY.minusDays(3));
        Transaction newSmall = transaction(asha, ravi, "5", "TRANSFER", DAY);

        assertThat(ids(service.findTransactions(id(asha), noFilter())))
                .containsExactly(newSmall.getTransactionId(), oldLarge.getTransactionId());

        TransactionFilter largest = new TransactionFilter(
                null, null, null, null, null, null, TransactionFilter.Sort.LARGEST, 1);
        assertThat(ids(service.findTransactions(id(asha), largest)))
                .containsExactly(oldLarge.getTransactionId());
    }

    @Test
    void filtersByAmountTypeAndDirection() {
        transaction(asha, ravi, "10", "TRANSFER", DAY);
        Transaction large = transaction(asha, ravi, "300", "TRANSFER", DAY);
        transaction(ravi, asha, "400", "TRANSFER", DAY);
        transaction(asha, bank, "350", "WITHDRAWAL", DAY);

        TransactionFilter filter = new TransactionFilter(null, null, new BigDecimal("300"),
                Direction.SENT, TransactionFilter.Type.TRANSFER, null, null, null);

        assertThat(ids(service.findTransactions(id(asha), filter)))
                .containsExactly(large.getTransactionId());
    }

    @Test
    void bothDaysOfAPeriodAreIncluded() {
        transactionAt(asha, ravi, "1", FIRST.atStartOfDay().minusSeconds(1));
        transactionAt(asha, ravi, "10", FIRST.atStartOfDay());
        transactionAt(asha, ravi, "20", LAST.atTime(23, 59, 59));
        transactionAt(asha, ravi, "1", LAST.plusDays(1).atStartOfDay());

        assertThat(service.getSummary(id(asha), FIRST, LAST).totalSent()).isEqualByComparingTo("30");
        assertThat(service.findTransactions(id(asha),
                new TransactionFilter(FIRST, LAST, null, null, null, null, null, null))).hasSize(2);
    }

    @Test
    void summaryCountsCashLikeTheDashboard() {
        transaction(asha, ravi, "100", "TRANSFER", DAY);
        transaction(asha, meera, "250.50", "TRANSFER", DAY);
        transaction(asha, bank, "40", "WITHDRAWAL", DAY);
        transaction(bank, asha, "1000", "DEPOSIT", DAY);
        transaction(ravi, asha, "7", "TRANSFER", DAY);

        AssistantSummaryDTO summary = service.getSummary(id(asha), FIRST, LAST);

        assertThat(summary.transactionCount()).isEqualTo(5);
        assertThat(summary.totalSent()).isEqualTo(new BigDecimal("390.50"));
        assertThat(summary.totalReceived()).isEqualTo(new BigDecimal("1007.00"));
        assertThat(summary.topRecipients())
                .extracting(AssistantSummaryDTO.RecipientTotal::counterparty)
                .containsExactly("Meera", "Ravi", "BankIt Cash");
        assertThat(summary.sentByCategory()).containsExactly(
                new AssistantSummaryDTO.CategoryTotal("UNCATEGORISED", new BigDecimal("350.50")),
                new AssistantSummaryDTO.CategoryTotal("CASH_WITHDRAWAL", new BigDecimal("40.00")));
    }

    @Test
    void onlyTheSenderSeesTheCategory() {
        Transaction transaction = transaction(asha, ravi, "80", "TRANSFER", DAY);
        transaction.setCategory("HEALTH");
        database.persistAndFlush(transaction);
        transaction(asha, ravi, "20", "TRANSFER", DAY);

        TransactionFilter health = new TransactionFilter(
                null, null, null, null, null, TransactionCategory.HEALTH, null, null);

        assertThat(service.findTransactions(id(asha), health)).singleElement()
                .satisfies(found -> assertThat(found.category()).isEqualTo("HEALTH"));
        assertThat(service.findTransactions(id(ravi), health)).isEmpty();
        assertThat(service.findTransactions(id(ravi), noFilter()))
                .allSatisfy(found -> assertThat(found.category()).isNull());
        assertThat(service.getSummary(id(asha), FIRST, LAST).sentByCategory()).containsExactly(
                new AssistantSummaryDTO.CategoryTotal("HEALTH", new BigDecimal("80.00")),
                new AssistantSummaryDTO.CategoryTotal("UNCATEGORISED", new BigDecimal("20.00")));
    }

    @Test
    void twoPeopleWithTheSameNameAreNotAddedTogether() {
        Account otherRavi = account("Ravi", "4444447777", "ACTIVE", "ravi2");
        transaction(asha, ravi, "10", "TRANSFER", DAY);
        transaction(asha, otherRavi, "20", "TRANSFER", DAY);

        assertThat(service.getSummary(id(asha), FIRST, LAST).topRecipients()).hasSize(2);
    }

    @Test
    void emptyPeriodIsZero() {
        AssistantSummaryDTO summary = service.getSummary(id(asha), FIRST, LAST);

        assertThat(summary.totalSent()).isEqualTo(new BigDecimal("0.00"));
        assertThat(summary.totalReceived()).isEqualTo(new BigDecimal("0.00"));
        assertThat(summary.topRecipients()).isEmpty();
    }

    @Test
    void onlyTheSenderSeesAFraudAlertAndWithoutTheLimits() {
        Transaction transaction = transaction(asha, ravi, "60000", "TRANSFER", DAY);
        database.persistAndFlush(FraudAlert.builder()
                .transaction(transaction)
                .ruleTriggered(FraudRule.HIGH_VALUE_TRANSACTION)
                .severity(FraudSeverity.HIGH)
                .status(FraudStatus.OPEN)
                .description("Transaction amount 60000 exceeded the threshold of 50000.")
                .createdAt(LocalDateTime.now())
                .build());

        assertThat(service.getFraudAlerts(id(ravi), null)).isEmpty();
        assertThat(service.getFraudAlerts(id(meera), null)).isEmpty();
        assertThat(service.getFraudAlerts(id(asha), null)).singleElement().satisfies(alert -> {
            assertThat(alert.transactionId()).isEqualTo(transaction.getTransactionId());
            assertThat(alert.recipient()).isEqualTo("Ravi");
            assertThat(alert.toString()).doesNotContain("50000");
        });
    }

    @ParameterizedTest
    @EnumSource(FraudRule.class)
    void noExplanationContainsANumber(FraudRule rule) {
        assertThat(InternalDataService.explain(rule)).isNotBlank().doesNotContainPattern("\\d");
    }

    @Test
    void wrongValuesAreRefused() {
        Long user = id(asha);

        assertThatThrownBy(() -> service.getSummary(user, LAST, FIRST))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.getFraudAlerts(user, 21))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.findTransactions(user,
                new TransactionFilter(null, null, null, null, null, null, null, 0)))
                .isInstanceOf(InvalidRequestException.class);
        assertThatThrownBy(() -> service.findTransactions(user,
                new TransactionFilter(null, null, new BigDecimal("-1"), null, null, null, null, null)))
                .isInstanceOf(InvalidRequestException.class);
    }

    private TransactionFilter noFilter() {
        return new TransactionFilter(null, null, null, null, null, null, null, null);
    }

    private Long id(Account account) {
        return account.getUser().getUserId();
    }

    private List<Long> ids(List<AssistantTransactionDTO> transactions) {
        return transactions.stream().map(AssistantTransactionDTO::transactionId).toList();
    }

    private Account account(String name, String number, String status) {
        return account(name, number, status, name);
    }

    private Account account(String name, String number, String status, String username) {
        User user = new User();
        user.setFullName(name);
        user.setUsername(username);
        user.setEmail(username + "@example.com");
        user.setPassword("not used");
        user.setStatus(status);
        database.persist(user);

        Account account = new Account();
        account.setUser(user);
        account.setAccountNo(number);
        account.setBalance(new BigDecimal("100"));
        account.setCurrency("INR");
        account.setStatus(status);
        return database.persistAndFlush(account);
    }

    private Transaction transaction(Account from, Account to, String amount, String type, LocalDate day) {
        return save(from, to, amount, type, day.atTime(12, 0));
    }

    private void transactionAt(Account from, Account to, String amount, LocalDateTime time) {
        save(from, to, amount, "TRANSFER", time);
    }

    private Transaction save(Account from, Account to, String amount, String type, LocalDateTime time) {
        Transaction transaction = new Transaction();
        transaction.setSenderAccount(from);
        transaction.setReceiverAccount(to);
        transaction.setAmount(new BigDecimal(amount));
        transaction.setTransactionType(type);
        transaction.setStatus("SUCCESS");
        transaction.setTransactionDate(time);
        return database.persistAndFlush(transaction);
    }
}
