package com.project.BankIt_backend.account;

import org.springframework.data.jpa.repository.EntityGraph;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.stereotype.Repository;

import java.util.List;
import java.util.Optional;

@Repository
public interface AccountRepository extends JpaRepository<Account, Long> {
    List<Account> findByUser_UserId(Long userId);
    Optional<Account> findByAccountNo(String accountNo);
    boolean existsByAccountNo(String accountNo);

    @EntityGraph(attributePaths = "user")
    List<Account> findAllByStatusNotOrderByAccountId(String status);
}
