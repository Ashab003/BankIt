package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.transaction.Transaction;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import java.math.BigDecimal;
import java.time.LocalDateTime;
import java.util.List;

//only reads. Every query needs the user id, and it always comes from the verified token.
//start is included, end is not
public interface InternalTransactionRepository
        extends Repository<Transaction, Long>, JpaSpecificationExecutor<Transaction> {

    //loads the names in the same query instead of one query per transaction
    @Override
    @EntityGraph(attributePaths = {"senderAccount.user", "receiverAccount.user"})
    Page<Transaction> findAll(Specification<Transaction> filter, Pageable pageable);

    interface NamedTotal {
        String getName();

        BigDecimal getTotal();
    }

    @Query("""
            SELECT COUNT(t)
            FROM Transaction t
            WHERE (t.senderAccount.user.userId = :userId OR t.receiverAccount.user.userId = :userId)
            AND t.transactionDate >= :start AND t.transactionDate < :end
            """)
    long countBetween(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    @Query("""
            SELECT COALESCE(SUM(t.amount), 0)
            FROM Transaction t
            WHERE t.receiverAccount.user.userId = :userId
            AND t.transactionDate >= :start AND t.transactionDate < :end
            """)
    BigDecimal totalReceivedBetween(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );

    //grouped by the id as well, so two people with the same name are not added together
    @Query("""
            SELECT r.fullName AS name, SUM(t.amount) AS total
            FROM Transaction t JOIN t.receiverAccount.user r
            WHERE t.senderAccount.user.userId = :userId
            AND t.transactionDate >= :start AND t.transactionDate < :end
            GROUP BY r.userId, r.fullName
            ORDER BY SUM(t.amount) DESC
            """)
    List<NamedTotal> sentByRecipient(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end,
            Pageable limit
    );

    @Query("""
            SELECT CASE WHEN t.transactionType = 'WITHDRAWAL' THEN 'CASH_WITHDRAWAL'
                        ELSE COALESCE(t.category, 'UNCATEGORISED') END AS name,
                   SUM(t.amount) AS total
            FROM Transaction t
            WHERE t.senderAccount.user.userId = :userId
            AND t.transactionDate >= :start AND t.transactionDate < :end
            GROUP BY t.transactionType, t.category
            """)
    List<NamedTotal> sentByCategory(
            @Param("userId") Long userId,
            @Param("start") LocalDateTime start,
            @Param("end") LocalDateTime end
    );
}
