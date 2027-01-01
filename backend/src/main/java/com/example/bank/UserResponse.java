package com.example.bank;

public record UserResponse(Long id, String email, String role, boolean enabled) {
    public UserResponse(AppUser user) {
        this(user.getId() != null ? user.getId() : null,
                user.getEmail(),
                user.getRole() != null ? user.getRole().name() : null,
                user.isEnabled());
    }
}
