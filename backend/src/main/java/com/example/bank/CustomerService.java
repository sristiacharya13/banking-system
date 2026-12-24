package com.example.bank;

import java.time.LocalDateTime;

import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.server.ResponseStatusException;

@Service
public class CustomerService {

    private final CustomerRepository customers;
    private final AppUserRepository appUsers;

    public CustomerService(CustomerRepository customers, AppUserRepository appUsers) {
        this.customers = customers;
        this.appUsers = appUsers;
    }

    @Transactional
    public CustomerProfileResponse createProfile(CustomerProfileRequest request, String email) {
        AppUser appUser = resolveAppUser(email);
        if (customers.existsByAppUser(appUser)) {
            throw new DuplicateProfileException("A profile already exists for this user");
        }
        Customer customer = new Customer();
        customer.setAppUser(appUser);
        LocalDateTime now = LocalDateTime.now();
        customer.setCreatedAt(now);
        customer.setUpdatedAt(now);
        applyRequest(customer, request);
        return new CustomerProfileResponse(customers.save(customer));
    }

    @Transactional(readOnly = true)
    public CustomerProfileResponse getProfile(String email) {
        AppUser appUser = resolveAppUser(email);
        Customer customer = customers.findByAppUser(appUser)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
        return new CustomerProfileResponse(customer);
    }

    @Transactional
    public CustomerProfileResponse updateProfile(CustomerProfileRequest request, String email) {
        AppUser appUser = resolveAppUser(email);
        Customer customer = customers.findByAppUser(appUser)
                .orElseThrow(() -> new ProfileNotFoundException("Profile not found"));
        applyRequest(customer, request);
        customer.setUpdatedAt(LocalDateTime.now());
        return new CustomerProfileResponse(customers.save(customer));
    }

    private AppUser resolveAppUser(String email) {
        return appUsers.findByEmailIgnoreCase(email)
                .orElseThrow(() -> new ResponseStatusException(HttpStatus.UNAUTHORIZED, "Authenticated user not found"));
    }

    private void applyRequest(Customer customer, CustomerProfileRequest request) {
        customer.setFullName(request.fullName());
        customer.setPhoneNumber(request.phoneNumber());
        customer.setDateOfBirth(request.dateOfBirth());
        customer.setAddress(request.address());
    }
}
