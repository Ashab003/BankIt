package com.project.BankIt_backend.fraud_detection;

import com.project.BankIt_backend.common.enums.FraudRule;
import com.project.BankIt_backend.common.enums.FraudStatus;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

@Repository
public interface FraudAlertRepository extends JpaRepository<FraudAlert, Long> {

    //loads both accounts and users in one query instead of one query per alert
    @EntityGraph(attributePaths = {"transaction.senderAccount.user", "transaction.receiverAccount.user"})
    Page<FraudAlert> findAllBy(Pageable pageable);

    @EntityGraph(attributePaths = {"transaction.senderAccount.user", "transaction.receiverAccount.user"})
    Page<FraudAlert> findAllByStatus(FraudStatus status, Pageable pageable);

    boolean existsByTransaction_TransactionIdAndRuleTriggered(Long transactionId, FraudRule ruleTriggered);
}
