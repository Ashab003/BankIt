package com.project.BankIt_backend.transaction;

import com.project.BankIt_backend.account.Account;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import com.project.BankIt_backend.common.exception.TransactionNotFoundException;
import com.project.BankIt_backend.transaction.dto.MyTransactionResponseDTO;
import com.project.BankIt_backend.transaction.dto.PaginatedTransactionResponseDTO;
import com.project.BankIt_backend.payment.dto.TransactionResponseDTO;
import com.project.BankIt_backend.user.User;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.data.domain.Sort;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.stereotype.Service;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;


/*
Name              Null?    Type
----------------- -------- -------------
TRANSACTIONID     NOT NULL NUMBER
SENDERACCOUNTID   NOT NULL NUMBER
RECEIVERACCOUNTID NOT NULL NUMBER
AMOUNT            NOT NULL NUMBER(18,2)
TRANSACTIONTYPE   NOT NULL VARCHAR2(50)
STATUS                     VARCHAR2(20)
REFERENCENUMBER            VARCHAR2(100)
DESCRIPTION                VARCHAR2(500)
TRANSACTIONDATE            TIMESTAMP(6)

*/

@Service
@RequiredArgsConstructor
public class TransactionService {
    private final TransactionRepository transactionRepository;

    public List<MyTransactionResponseDTO> getAllTransactions() {
        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();


        return transactionRepository
                .findBySenderAccount_User_UsernameOrReceiverAccount_User_Username(
                        username,
                        username
                )
                .stream()
                .map(transaction -> convertToMyTrTDTO(transaction, username))
                .toList();

    }

    //for pagination in front-end
    public PaginatedTransactionResponseDTO getAllTransactions(
            int page,
            int size
    )
    {
        if (page < 0) {
            throw new InvalidRequestException("Page cannot be negative");
        }
        if (size < 1 || size > 100) {
            throw new InvalidRequestException("Size must be between 1 and 100");
        }

        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        Pageable pageable =
                PageRequest.of(
                        page,
                        size,
                        Sort.by("transactionDate")
                                .descending()
                );

        System.out.println("PAGE = " + page);
        System.out.println("SIZE = " + size);
        System.out.println("USERNAME = " + username);

        Page<MyTransactionResponseDTO> transactionPage =
                transactionRepository
                        .findBySenderAccount_User_UsernameOrReceiverAccount_User_Username(
                                username,
                                username,
                                pageable
                        )
                        .map(transaction -> convertToMyTrTDTO(transaction, username));

        return new PaginatedTransactionResponseDTO(
                transactionPage.getContent(),
                transactionPage.getNumber(),
                transactionPage.getTotalPages(),
                !transactionPage.isLast(),
                transactionPage.getTotalElements()
        );
    }

    public TransactionResponseDTO getTransactionById(Long transactionId) {

        String username = SecurityContextHolder
                .getContext()
                .getAuthentication()
                .getName();

        Transaction transaction = transactionRepository
                .findByIdForUser(transactionId, username)
                .orElseThrow(() ->
                        new TransactionNotFoundException("Transaction not found"));

        return convertToTrDTO(transaction);
    }

    public TransactionResponseDTO convertToTrDTO(Transaction transaction){
        return new TransactionResponseDTO(
                transaction.getTransactionId(),
                transaction.getSenderAccount().getAccountNo(),
                transaction.getReceiverAccount().getAccountNo(),
                transaction.getAmount(),
                transaction.getTransactionType(),
                transaction.getStatus(),
                transaction.getReferenceNumber(),
                transaction.getDescription(),
                transaction.getTransactionDate()
        );
    }

    public MyTransactionResponseDTO convertToMyTrTDTO(Transaction transaction, String currentUsername){

        User sender = transaction.getSenderAccount().getUser();
        boolean sentByMe = sender.getUsername().equals(currentUsername);

        return new MyTransactionResponseDTO(
                transaction.getReceiverAccount().getUser().getFullName(),
                transaction.getAmount(),
                transaction.getTransactionDate(),
                sender.getFullName(),
                sentByMe ? "SENT" : "RECEIVED",
                transaction.getTransactionType()
        );
    }

    public Transaction saveTransaction(
            Account senderAccount,
            Account receiverAccount,
            BigDecimal amount,
            String description
    ) {
        return saveTransaction(senderAccount, receiverAccount, amount, description, "TRANSFER");
    }

    //type is TRANSFER, DEPOSIT or WITHDRAWAL
    public Transaction saveTransaction(
            Account senderAccount,
            Account receiverAccount,
            BigDecimal amount,
            String description,
            String type
    ) {

        Transaction transaction =
                new Transaction();

        transaction.setSenderAccount(
                senderAccount
        );

        transaction.setReceiverAccount(
                receiverAccount
        );

        transaction.setAmount(amount);

        transaction.setTransactionType(
                type
        );

        transaction.setStatus(
                "SUCCESS"
        );

        transaction.setReferenceNumber(
                "CR7-" +
                        System.currentTimeMillis()
        );

        transaction.setDescription(
                description
        );

        transaction.setTransactionDate(
                LocalDateTime.now()
        );

        return transactionRepository
                .save(transaction);
    }
}
