package com.example.bank;

import java.util.List;
import org.springframework.data.jpa.repository.JpaRepository;

public interface CardRepository extends JpaRepository<Card, Long> {
    List<Card> findByAccountAppUserOrderByCreatedAtDesc(AppUser user);
    List<Card> findAllByOrderByCreatedAtDesc();
    boolean existsByAccountAndStatusNotIn(Account account, List<Card.Status> closed);
}