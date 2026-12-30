package com.project.BankIt_backend.payment;

import jakarta.persistence.*;
import lombok.AllArgsConstructor;
import lombok.Data;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

//remembers which transfer was made with which Idempotency-Key, so the same transfer is never paid twice
@Entity
@AllArgsConstructor
@NoArgsConstructor
@Data
@Table(
        name = "TRANSFER_KEYS",
        uniqueConstraints = @UniqueConstraint(
                name = "UK_TRANSFER_KEYS_USER_KEY",
                columnNames = {"USER_ID", "IDEMPOTENCY_KEY"}
        )
)
public class TransferKey {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    @Column(name = "TRANSFER_KEY_ID")
    private Long transferKeyId;

    @Column(name = "USER_ID", nullable = false)
    private Long userId;

    @Column(name = "IDEMPOTENCY_KEY", nullable = false, length = 100)
    private String idempotencyKey;

    @Column(name = "TRANSACTION_ID", nullable = false)
    private Long transactionId;

    @Column(name = "CREATED_AT", nullable = false)
    private LocalDateTime createdAt;
}
