package com.example.bank;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.domain.Specification;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface TransactionRecordRepository extends JpaRepository<TransactionRecord, Long>, JpaSpecificationExecutor<TransactionRecord> {
    Optional<TransactionRecord> findByTransactionNumber(String transactionNumber);
    Optional<TransactionRecord> findByIdempotencyKey(String idempotencyKey);
    List<TransactionRecord> findByAccount(Account account);
}
