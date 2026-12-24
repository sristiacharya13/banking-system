package com.example.bank;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record CustomerProfileResponse(
        Long id,
        String fullName,
        String phoneNumber,
        LocalDate dateOfBirth,
        String address,
        LocalDateTime createdAt,
        LocalDateTime updatedAt
) {
    public CustomerProfileResponse(Customer customer) {
        this(
                customer.getId(),
                customer.getFullName(),
                customer.getPhoneNumber(),
                customer.getDateOfBirth(),
                customer.getAddress(),
                customer.getCreatedAt(),
                customer.getUpdatedAt()
        );
    }
}
