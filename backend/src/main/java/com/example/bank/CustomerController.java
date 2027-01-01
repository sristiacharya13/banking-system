package com.example.bank;

import jakarta.validation.Valid;

import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/customers")
@PreAuthorize("hasRole('CUSTOMER')")
public class CustomerController {

    private final CustomerService customerService;

    public CustomerController(CustomerService customerService) {
        this.customerService = customerService;
    }

    @PostMapping("/profile")
    public CustomerProfileResponse createProfile(@Valid @RequestBody CustomerProfileRequest request, Authentication auth) {
        return customerService.createProfile(request, auth.getName());
    }

    @GetMapping("/me")
    public CustomerProfileResponse getProfile(Authentication auth) {
        return customerService.getProfile(auth.getName());
    }

    @PutMapping("/me")
    public CustomerProfileResponse updateProfile(@Valid @RequestBody CustomerProfileRequest request, Authentication auth) {
        return customerService.updateProfile(request, auth.getName());
    }
}
