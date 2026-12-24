package com.example.bank;

public record CreateUserRequest(String email, AppUser.Role role) {
}
