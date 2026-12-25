package com.example.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.time.LocalDate;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class CustomerServiceTest {

    @Autowired
    private CustomerService customerService;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRecordRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        appUserRepository.deleteAll();
    }

    private AppUser createCustomer(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.CUSTOMER);
        user.setEnabled(true);
        return appUserRepository.save(user);
    }

    private CustomerProfileRequest request(String fullName) {
        return new CustomerProfileRequest(fullName, "1234567890", LocalDate.of(1990, 1, 1), "123 Main St");
    }

    @Test
    void createProfile_shouldCreateAndReturnProfile() {
        createCustomer("cust@example.com");

        CustomerProfileResponse response = customerService.createProfile(request("John Doe"), "cust@example.com");

        assertThat(response.id()).isNotNull();
        assertThat(response.fullName()).isEqualTo("John Doe");
        assertThat(response.phoneNumber()).isEqualTo("1234567890");
        assertThat(response.dateOfBirth()).isEqualTo(LocalDate.of(1990, 1, 1));
        assertThat(response.address()).isEqualTo("123 Main St");
        assertThat(response.createdAt()).isNotNull();
        assertThat(response.updatedAt()).isNotNull();
    }

    @Test
    void createProfile_shouldRejectDuplicateProfile() {
        createCustomer("cust@example.com");
        customerService.createProfile(request("John Doe"), "cust@example.com");

        assertThrows(DuplicateProfileException.class,
                () -> customerService.createProfile(request("Jane Doe"), "cust@example.com"));
    }

    @Test
    void getProfile_shouldReturnOwnProfile() {
        createCustomer("cust@example.com");
        customerService.createProfile(request("John Doe"), "cust@example.com");

        CustomerProfileResponse response = customerService.getProfile("cust@example.com");

        assertThat(response.fullName()).isEqualTo("John Doe");
    }

    @Test
    void updateProfile_shouldUpdateOwnProfile() {
        createCustomer("cust@example.com");
        customerService.createProfile(request("Old Name"), "cust@example.com");

        CustomerProfileResponse response = customerService.updateProfile(
                new CustomerProfileRequest("New Name", "9876543210", LocalDate.of(1995, 5, 5), "New Address"),
                "cust@example.com");

        assertThat(response.fullName()).isEqualTo("New Name");
        assertThat(response.phoneNumber()).isEqualTo("9876543210");
        assertThat(response.dateOfBirth()).isEqualTo(LocalDate.of(1995, 5, 5));
        assertThat(response.address()).isEqualTo("New Address");
    }

    @Test
    void getProfile_shouldThrowWhenNotFound() {
        createCustomer("cust@example.com");

        assertThrows(ProfileNotFoundException.class, () -> customerService.getProfile("cust@example.com"));
    }

    @Test
    void updateProfile_shouldThrowWhenNotFound() {
        createCustomer("cust@example.com");

        assertThrows(ProfileNotFoundException.class,
                () -> customerService.updateProfile(request("New Name"), "cust@example.com"));
    }
}
