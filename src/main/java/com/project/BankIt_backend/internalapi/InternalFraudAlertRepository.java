package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.fraud_detection.FraudAlert;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.repository.Repository;

import java.util.List;

public interface InternalFraudAlertRepository extends Repository<FraudAlert, Long> {

    //only for the sender. The receiver must not learn that the transfer of someone else was flagged
    @EntityGraph(attributePaths = {"transaction.receiverAccount.user"})
    List<FraudAlert> findByTransaction_SenderAccount_User_UserIdOrderByAlertIdDesc(
            Long userId, Pageable limit);
}
