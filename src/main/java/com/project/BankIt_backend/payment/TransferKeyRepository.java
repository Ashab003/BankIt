package com.project.BankIt_backend.payment;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.Optional;

@Repository
public interface TransferKeyRepository extends JpaRepository<TransferKey, Long> {

    Optional<TransferKey> findByUserIdAndIdempotencyKey(Long userId, String idempotencyKey);
}
