package com.example.bank;

import java.time.LocalDateTime;
import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.JpaSpecificationExecutor;

public interface BeneficiaryRepository extends JpaRepository<Beneficiary, Long>, JpaSpecificationExecutor<Beneficiary> {
    List<Beneficiary> findByAccount(Account account);
    List<Beneficiary> findByStatus(Beneficiary.Status status);
    List<Beneficiary> findByAccountAndStatus(Account account, Beneficiary.Status status);
    List<Beneficiary> findByWaitingPeriodEndsAtBeforeAndStatus(LocalDateTime now, Beneficiary.Status status);

    boolean existsByAccountAndAccountNumberAndIfscAndStatusNotAndIdNot(
        Account account, String accountNumber, String ifsc, Beneficiary.Status status, Long id);
}
