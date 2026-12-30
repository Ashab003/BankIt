package com.project.BankIt_backend.payment;

import com.project.BankIt_backend.common.enums.RequestStatus;
import com.project.BankIt_backend.user.User;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;
import org.springframework.stereotype.Repository;

import java.util.Arrays;
import java.util.List;
import java.util.Optional;

@Repository
public interface PaymentRequestRepository extends JpaRepository<PaymentRequest, Long> {

    //locks the request, so it can only be approved or rejected once
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("SELECT p FROM PaymentRequest p WHERE p.requestId = :id")
    Optional<PaymentRequest> findByIdForUpdate(@Param("id") Long id);

    List<PaymentRequest> findAllByRequestedFrom(User user);

    List<PaymentRequest> findAllByStatus(RequestStatus status);

    List<PaymentRequest> findAllByRequestedFromAndStatus(User requestedFrom, RequestStatus status);

    List<PaymentRequest> findAllByRequester(User requester);

    long countByStatusAndRequester_UserId(RequestStatus status, Long userId);
}
