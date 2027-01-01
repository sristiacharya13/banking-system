package com.example.bank;

import jakarta.validation.constraints.NotBlank;
import jakarta.validation.constraints.NotNull;
import jakarta.validation.constraints.Pattern;

public record CreateUserRequest(
        @NotBlank
        @Pattern(regexp = "(?i)^(?=[a-z0-9.]{6,30}@)[a-z0-9]+(\\.[a-z0-9]+)*@gmail\\.com$",
                 message = "Enter a valid Gmail address")
        String email,

        @NotNull
        AppUser.Role role) {
}