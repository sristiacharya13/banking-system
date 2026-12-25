package com.example.bank;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface AccountRepository extends JpaRepository<Account, Long> {
    List<Account> findByAppUser(AppUser appUser);
    List<Account> findByStatus(Account.Status status);
    boolean existsByAccountNumber(String accountNumber);
}
