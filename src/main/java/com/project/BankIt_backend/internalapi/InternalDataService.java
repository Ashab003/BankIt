package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import com.project.BankIt_backend.fraud_detection.FraudAlert;
import com.project.BankIt_backend.internalapi.dto.*;
import com.project.BankIt_backend.internalapi.dto.AssistantSummaryDTO.CategoryTotal;
import com.project.BankIt_backend.internalapi.dto.AssistantSummaryDTO.RecipientTotal;
import com.project.BankIt_backend.transaction.Transaction;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.math.BigDecimal;
import java.math.RoundingMode;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.List;

//the data the AI assistant may see. It only reads, and only the data of the given user
@Service
@RequiredArgsConstructor
@Transactional(readOnly = true)
public class InternalDataService {

    private static final int DEFAULT_LIMIT = 10;
    private static final int MAX_LIMIT = 20;
    private static final int TOP_RECIPIENTS = 5;

    private final AccountRepository accountRepository;
    private final InternalTransactionRepository transactionRepository;
    private final InternalFraudAlertRepository fraudAlertRepository;

    public List<AssistantAccountDTO> getAccounts(Long userId) {
        return accountRepository.findByUser_UserId(userId).stream()
                .map(this::toAccount)
                .toList();
    }

    public List<AssistantTransactionDTO> findTransactions(Long userId, TransactionFilter filter) {

        checkDates(filter.fromDate(), filter.toDate());

        if (filter.minAmount() != null && filter.minAmount().signum() <= 0) {
            throw new InvalidRequestException("Minimum amount must be greater than zero");
        }

        //the id decides when two dates or amounts are the same, so the order never changes
        Sort order = filter.sort() == TransactionFilter.Sort.LARGEST
                ? Sort.by("amount", "transactionId").descending()
                : Sort.by("transactionDate", "transactionId").descending();

        PageRequest page = PageRequest.of(0, checkLimit(filter.limit()), order);

        return transactionRepository.findAll(matching(userId, filter), page)
                .map(transaction -> toTransaction(transaction, userId))
                .getContent();
    }

    //same meaning as on the dashboard: withdrawals count as sent and deposits as received
    public AssistantSummaryDTO getSummary(Long userId, LocalDate fromDate, LocalDate toDate) {

        checkDates(fromDate, toDate);

        LocalDateTime start = fromDate.atStartOfDay();
        LocalDateTime end = toDate.plusDays(1).atStartOfDay();

        List<CategoryTotal> categories = transactionRepository.sentByCategory(userId, start, end).stream()
                .map(total -> new CategoryTotal(total.getName(), money(total.getTotal())))
                .sorted(Comparator.comparing(CategoryTotal::amount).reversed())
                .toList();

        List<RecipientTotal> recipients = transactionRepository
                .sentByRecipient(userId, start, end, PageRequest.of(0, TOP_RECIPIENTS)).stream()
                .map(total -> new RecipientTotal(total.getName(), money(total.getTotal())))
                .toList();

        //added up from the categories, so the parts always match the total
        BigDecimal totalSent = categories.stream()
                .map(CategoryTotal::amount)
                .reduce(money(BigDecimal.ZERO), BigDecimal::add);

        return new AssistantSummaryDTO(
                fromDate,
                toDate,
                transactionRepository.countBetween(userId, start, end),
                totalSent,
                money(transactionRepository.totalReceivedBetween(userId, start, end)),
                recipients,
                categories
        );
    }

    public List<AssistantFraudAlertDTO> getFraudAlerts(Long userId, Integer limit) {
        return fraudAlertRepository
                .findByTransaction_SenderAccount_User_UserIdOrderByAlertIdDesc(
                        userId, PageRequest.of(0, checkLimit(limit)))
                .stream()
                .map(this::toFraudAlert)
                .toList();
    }

    //the user is always part of the filter, everything else only if it was asked for
    private Specification<Transaction> matching(Long userId, TransactionFilter filter) {
        return (transaction, query, builder) -> {

            Predicate sent = builder.equal(
                    transaction.get("senderAccount").get("user").get("userId"), userId);
            Predicate received = builder.equal(
                    transaction.get("receiverAccount").get("user").get("userId"), userId);

            List<Predicate> all = new ArrayList<>();

            if (filter.direction() == null) {
                all.add(builder.or(sent, received));
            } else {
                all.add(filter.direction() == Direction.SENT ? sent : received);
            }
            if (filter.fromDate() != null) {
                all.add(builder.greaterThanOrEqualTo(
                        transaction.get("transactionDate"), filter.fromDate().atStartOfDay()));
            }
            if (filter.toDate() != null) {
                all.add(builder.lessThan(
                        transaction.get("transactionDate"), filter.toDate().plusDays(1).atStartOfDay()));
            }
            if (filter.minAmount() != null) {
                all.add(builder.greaterThanOrEqualTo(transaction.get("amount"), filter.minAmount()));
            }
            if (filter.type() != null) {
                all.add(builder.equal(transaction.get("transactionType"), filter.type().name()));
            }
            if (filter.category() != null) {
                //only on money this customer sent, otherwise the filter would reveal the sender's choice
                all.add(sent);
                all.add(builder.equal(transaction.get("category"), filter.category().name()));
            }

            return builder.and(all.toArray(Predicate[]::new));
        };
    }

    private void checkDates(LocalDate fromDate, LocalDate toDate) {
        if (fromDate != null && toDate != null && fromDate.isAfter(toDate)) {
            throw new InvalidRequestException("From date cannot be after to date");
        }
    }

    private int checkLimit(Integer limit) {
        if (limit == null) {
            return DEFAULT_LIMIT;
        }
        if (limit < 1 || limit > MAX_LIMIT) {
            throw new InvalidRequestException("Limit must be between 1 and " + MAX_LIMIT);
        }
        return limit;
    }

    private AssistantAccountDTO toAccount(Account account) {
        String number = account.getAccountNo();
        return new AssistantAccountDTO(
                number.substring(Math.max(0, number.length() - 4)),
                money(account.getBalance()),
                account.getCurrency(),
                account.getStatus()
        );
    }

    private AssistantTransactionDTO toTransaction(Transaction transaction, Long userId) {

        boolean sentByMe = transaction.getSenderAccount().getUser().getUserId().equals(userId);
        Account other = sentByMe ? transaction.getReceiverAccount() : transaction.getSenderAccount();

        return new AssistantTransactionDTO(
                transaction.getTransactionId(),
                transaction.getTransactionDate(),
                sentByMe ? Direction.SENT : Direction.RECEIVED,
                transaction.getTransactionType(),
                money(transaction.getAmount()),
                other.getUser().getFullName(),
                transaction.getDescription(),
                transaction.getStatus(),
                sentByMe ? transaction.getCategory() : null
        );
    }

    private AssistantFraudAlertDTO toFraudAlert(FraudAlert alert) {
        Transaction transaction = alert.getTransaction();
        return new AssistantFraudAlertDTO(
                alert.getAlertId(),
                transaction.getTransactionId(),
                transaction.getTransactionDate(),
                money(transaction.getAmount()),
                transaction.getReceiverAccount().getUser().getFullName(),
                alert.getRuleTriggered(),
                explain(alert.getRuleTriggered()),
                alert.getSeverity(),
                alert.getStatus()
        );
    }

    //without any numbers, otherwise someone could stay just below the limits
    static String explain(FraudRule rule) {
        return switch (rule) {
            case HIGH_VALUE_TRANSACTION -> "The amount of this transfer was very high.";
            case RAPID_TRANSFERS -> "Several transfers were made from your account in a short time.";
            case UNUSUAL_AMOUNT -> "The amount was much higher than your usual transfers.";
            case ACCOUNT_DRAINING -> "The transfer used most of the money in your account.";
        };
    }

    //Oracle returns 450 for 450.00, the assistant should always see both decimals
    private BigDecimal money(BigDecimal amount) {
        return amount.setScale(2, RoundingMode.HALF_UP);
    }
}
