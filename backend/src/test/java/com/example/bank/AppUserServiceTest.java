package com.example.bank;

import static org.assertj.core.api.Assertions.assertThat;
import static org.junit.jupiter.api.Assertions.assertThrows;

import java.util.List;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@Transactional
class AppUserServiceTest {

    @Autowired
    private AppUserService userService;

    @Autowired
    private AppUserRepository userRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRecordRepository transactionRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        userRepository.deleteAll();
    }

    @Test
    void createEmployee_shouldCreateTeller() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);

        assertThat(user.getId()).isNotNull();
        assertThat(user.getEmail()).isEqualTo("teller@example.com");
        assertThat(user.getRole()).isEqualTo(AppUser.Role.TELLER);
        assertThat(user.isEnabled()).isTrue();
    }

    @Test
    void createEmployee_shouldCreateManager() {
        AppUser user = userService.createEmployee("manager@example.com", AppUser.Role.MANAGER);

        assertThat(user.getId()).isNotNull();
        assertThat(user.getRole()).isEqualTo(AppUser.Role.MANAGER);
        assertThat(user.isEnabled()).isTrue();
    }

    @Test
    void createEmployee_shouldRejectAdminRole() {
        assertThrows(IllegalArgumentException.class,
                () -> userService.createEmployee("admin@example.com", AppUser.Role.ADMIN));
    }

    @Test
    void createEmployee_shouldRejectCustomerRole() {
        assertThrows(IllegalArgumentException.class,
                () -> userService.createEmployee("customer@example.com", AppUser.Role.CUSTOMER));
    }

    @Test
    void createEmployee_shouldRejectDuplicateEmail() {
        userService.createEmployee("dup@example.com", AppUser.Role.TELLER);
        assertThrows(IllegalArgumentException.class,
                () -> userService.createEmployee("dup@example.com", AppUser.Role.MANAGER));
    }

    @Test
    void updateRole_shouldChangeRole() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);
        AppUser updated = userService.updateRole(user.getId(), AppUser.Role.MANAGER);

        assertThat(updated.getRole()).isEqualTo(AppUser.Role.MANAGER);
    }

    @Test
    void updateRole_shouldRejectAdminRole() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);
        assertThrows(IllegalArgumentException.class,
                () -> userService.updateRole(user.getId(), AppUser.Role.ADMIN));
    }

    @Test
    void updateRole_shouldRejectCustomerRole() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);
        assertThrows(IllegalArgumentException.class,
                () -> userService.updateRole(user.getId(), AppUser.Role.CUSTOMER));
    }

    @Test
    void updateRole_shouldThrowWhenNotFound() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> userService.updateRole(999L, AppUser.Role.MANAGER));
    }

    @Test
    void updateEnabled_shouldDisableUser() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);
        AppUser updated = userService.updateEnabled(user.getId(), false);

        assertThat(updated.isEnabled()).isFalse();
    }

    @Test
    void updateEnabled_shouldEnableUser() {
        AppUser user = userService.createEmployee("teller@example.com", AppUser.Role.TELLER);
        userService.updateEnabled(user.getId(), false);
        AppUser updated = userService.updateEnabled(user.getId(), true);

        assertThat(updated.isEnabled()).isTrue();
    }

    @Test
    void updateEnabled_shouldThrowWhenNotFound() {
        assertThrows(org.springframework.web.server.ResponseStatusException.class,
                () -> userService.updateEnabled(999L, true));
    }

    @Test
    void listUsers_shouldReturnAllUsers() {
        userService.createEmployee("a@example.com", AppUser.Role.TELLER);
        userService.createEmployee("b@example.com", AppUser.Role.MANAGER);

        List<AppUser> users = userService.listUsers();

        assertThat(users).hasSize(2);
    }
}
