package com.project.BankIt_backend.statement;

import com.openhtmltopdf.pdfboxout.PdfRendererBuilder;
import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.transaction.Transaction;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.account.AccountRepository;
import com.project.BankIt_backend.transaction.TransactionRepository;
import com.project.BankIt_backend.user.UserService;
import com.project.BankIt_backend.common.exception.AccountNotFoundException;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.web.util.HtmlUtils;
import java.io.IOException;
import java.io.InputStream;
import java.nio.charset.StandardCharsets;
import java.io.ByteArrayOutputStream;
import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;

@Service
@RequiredArgsConstructor
public class StatementService {

    private final UserService userService;
    private final TransactionRepository transactionRepository;
    private final AccountRepository accountRepository;

    public byte[] generateStatementPdf(
            LocalDate startDate,
            LocalDate endDate) throws Exception {

        if (endDate.isBefore(startDate)) {
            throw new InvalidRequestException("End date cannot be before start date");
        }

        String html =
                generateStatementHtml(
                        startDate,
                        endDate
                );

        ByteArrayOutputStream outputStream =
                new ByteArrayOutputStream();

        PdfRendererBuilder builder =
                new PdfRendererBuilder();

        builder.withHtmlContent(
                html,
                null
        );

        builder.toStream(outputStream);

        builder.run();

        return outputStream.toByteArray();
    }

    public String generateStatementHtml(LocalDate startDate, LocalDate endDate) throws IOException {

        InputStream inputStream = getClass()
                .getClassLoader()
                .getResourceAsStream("templates/statement.html");

        if(inputStream == null){
            throw new RuntimeException("statement.html not found");
        }

        String html = new String(inputStream.readAllBytes(), StandardCharsets.UTF_8);

        User currentUser = userService.getCurrentUser();

        //the end date itself is included, so we take everything before the next day starts
        LocalDateTime start = startDate.atStartOfDay();
        LocalDateTime end = endDate.plusDays(1).atStartOfDay();

        List<Transaction> transactions = transactionRepository.getStatementTransactions(
                currentUser.getUserId(),
                start,
                end
        );

        List<Account> accounts = accountRepository.findByUser_UserId(currentUser.getUserId());
        if (accounts.isEmpty()) {
            throw new AccountNotFoundException("Account not found");
        }
        Account primaryAccount = accounts.get(0);

        BigDecimal currentBalance = accounts.stream()
                .map(Account::getBalance)
                .reduce(BigDecimal.ZERO, BigDecimal::add);

        //totals only for the selected dates
        BigDecimal totalSent = BigDecimal.ZERO;
        BigDecimal totalReceived = BigDecimal.ZERO;

        for (Transaction transaction : transactions) {
            if (isReceivedBy(transaction, currentUser)) {
                totalReceived = totalReceived.add(transaction.getAmount());
            } else {
                totalSent = totalSent.add(transaction.getAmount());
            }
        }

        //balance at the end date = balance now, without everything that happened after the end date
        BigDecimal closingBalance = currentBalance
                .subtract(transactionRepository.getTotalReceivedSince(accounts, end))
                .add(transactionRepository.getTotalSentSince(accounts, end));

        DateTimeFormatter dateFormatter = DateTimeFormatter.ofPattern("dd MMM yyyy");

        html = html.replace("{{GENERATED_DATE}}", LocalDate.now().format(dateFormatter));
        html = html.replace("{{START_DATE}}", startDate.format(dateFormatter));
        html = html.replace("{{END_DATE}}", endDate.format(dateFormatter));

        // Assuming your User entity has these getters
        html = html.replace("{{FULL_NAME}}", safeText(currentUser.getFullName()));
        html = html.replace("{{EMAIL}}", safeText(currentUser.getEmail()));
        html = html.replace("{{PHONE_NUMBER}}", safeText(currentUser.getPhoneNumber()));
        html = html.replace("{{ACCOUNT_NUMBER}}", primaryAccount.getAccountNo());

        // 2. REPLACING TOTALS
        html = html.replace("{{CURRENT_BALANCE}}", currentBalance.toString());
        html = html.replace("{{TOTAL_SENT}}", totalSent.toString());
        html = html.replace("{{TOTAL_RECEIVED}}", totalReceived.toString());
        html = html.replace("{{TOTAL_TRANSACTIONS}}", String.valueOf(transactions.size()));
        html = html.replace("{{CLOSING_BALANCE}}", closingBalance.toString());

        StringBuilder transactionRows = new StringBuilder();

        for(Transaction transaction : transactions) {

            // Determine amount color (Green for positive/received, Dark for negative/sent)
            boolean isPositive = isReceivedBy(transaction, currentUser);
            String amountClass = isPositive ? "amount-positive" : "amount-negative";
            String amountPrefix = isPositive ? "+" : "-"; // amounts are stored as positive, so we add the sign

            // Determine badge color based on status
            String badgeClass =
                    "success".equalsIgnoreCase(transaction.getStatus())
                            ? "badge-completed"
                            : "badge-pending";

            transactionRows.append("""
            <tr>
                <td class="col-date">%s</td>
                <td class="col-type">%s</td>
                <td class="col-ref">%s</td>
                <td>%s</td>
                <td class="col-amount %s">%s%s</td>
                <td class="col-status"><span class="badge %s">%s</span></td>
            </tr>
            """.formatted(
                    transaction.getTransactionDate().format(dateFormatter), // Format date nicely
                    safeText(transaction.getTransactionType()),
                    safeText(transaction.getReferenceNumber()),
                    safeText(transaction.getDescription()),
                    amountClass,
                    amountPrefix,
                    transaction.getAmount(),
                    badgeClass,
                    safeText(transaction.getStatus())
            ));
        }

        html = html.replace("{{TRANSACTION_ROWS}}", transactionRows.toString());

        return html;
    }

    private boolean isReceivedBy(Transaction transaction, User user) {
        return transaction.getReceiverAccount()
                .getUser()
                .getUserId()
                .equals(user.getUserId());
    }

    //text typed by users can contain characters like & or < which break the PDF, so we make it safe here
    private String safeText(String text) {

        if (text == null || text.isBlank()) {
            return "-";
        }

        //removing characters which are not allowed in XML at all
        String allowedOnly = text.replaceAll(
                "[^\\x09\\x0A\\x0D\\x20-\\uD7FF\\uE000-\\uFFFD\\x{10000}-\\x{10FFFF}]",
                ""
        );

        return HtmlUtils.htmlEscape(allowedOnly, "UTF-8");
    }
}
