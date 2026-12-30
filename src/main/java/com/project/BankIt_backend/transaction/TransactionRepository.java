package com.project.BankIt_backend.transaction;

import com.project.BankIt_backend.account.Account;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

@Repository
public interface TransactionRepository extends JpaRepository<Transaction, Long> {
    Optional<Transaction> findBySenderAccount(Account senderAccountId);
    Optional<Transaction> findByReceiverAccount(Account receiverAccountId);

    List<Transaction> findBySenderAccount_User_Username(String username);

    Transaction findByTransactionId(Long transactionId);

    List<Transaction>
    findBySenderAccount_User_UsernameOrReceiverAccount_User_Username(
            String senderUsername,
            String receiverUsername
    );

    //for pagination in front-end
    Page<Transaction>
    findBySenderAccount_User_UsernameOrReceiverAccount_User_Username(
            String senderUsername,
            String receiverUsername,
            Pageable pageable
    );

    // counts transactions of the given accounts from this time onwards
    @Query("""
       SELECT COUNT(t)
       FROM Transaction t
       WHERE (t.senderAccount IN :accounts OR t.receiverAccount IN :accounts)
       AND t.transactionDate >= :from
       """)
    long countTransactionsSince(
            @Param("accounts") List<Account> accounts,
            @Param("from") LocalDateTime from
    );

    // total money sent from the given accounts from this time onwards, returns 0 if there is none
    @Query("""
       SELECT COALESCE(SUM(t.amount),0)
       FROM Transaction t
       WHERE t.senderAccount IN :accounts
       AND t.transactionDate >= :from
       """)
    BigDecimal getTotalSentSince(
            @Param("accounts") List<Account> accounts,
            @Param("from") LocalDateTime from
    );

    // total money received by the given accounts from this time onwards, returns 0 if there is none
    @Query("""
       SELECT COALESCE(SUM(t.amount),0)
       FROM Transaction t
       WHERE t.receiverAccount IN :accounts
       AND t.transactionDate >= :from
       """)
    BigDecimal getTotalReceivedSince(
            @Param("accounts") List<Account> accounts,
            @Param("from") LocalDateTime from
    );

    //takes a userId and a time range (from start, up to but not including end), pulls every transaction
    // where that user was involved as either the sender or receiver during
    // that time window, sorts them from newest to oldest, and returns them
    // as a clean List<Transaction>

    @Query("""
        SELECT t
        FROM Transaction t
        WHERE
        (
            t.senderAccount.user.userId = :userId
            OR
            t.receiverAccount.user.userId = :userId
        )
        AND
        t.transactionDate >= :start AND t.transactionDate < :end
        ORDER BY t.transactionDate DESC
    """)
    List<Transaction> getStatementTransactions(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("""
        SELECT t
        FROM Transaction t
        JOIN FETCH t.senderAccount
        JOIN FETCH t.receiverAccount
        WHERE t.transactionId = :id
    """)
    Optional<Transaction> findByIdWithAccounts(Long id);

    List<Transaction> findTop10BySenderAccountAndTransactionTypeAndTransactionIdLessThanOrderByTransactionIdDesc(
            Account senderAccount, String transactionType, Long transactionId);

    List<Transaction> findBySenderAccountAndTransactionTypeAndTransactionDateAfter(
            Account account, String transactionType, LocalDateTime time);

    //finds the transaction only if this user sent it or received it
    @Query("""                                                                                                       
      SELECT t                                                                                                     
      FROM Transaction t                                                                                           
      JOIN FETCH t.senderAccount s                                                                                 
      JOIN FETCH t.receiverAccount r                                                                               
      WHERE t.transactionId = :id                                                                                  
      AND (s.user.username = :username OR r.user.username = :username)                                             
  """)
    Optional<Transaction> findByIdForUser(
            @Param("id") Long id,
            @Param("username") String username
    );
}
