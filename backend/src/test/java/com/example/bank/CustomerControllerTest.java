package com.example.bank;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.put;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class CustomerControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AppUserRepository appUserRepository;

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
        appUserRepository.deleteAll();
        AppUser user = new AppUser();
        user.setEmail("cust@example.com");
        user.setRole(AppUser.Role.CUSTOMER);
        user.setEnabled(true);
        appUserRepository.save(user);
    }

    private String json(String fullName, String phone, String dob, String address) {
        return "{\"fullName\":\"" + fullName + "\",\"phoneNumber\":\"" + phone
                + "\",\"dateOfBirth\":\"" + dob + "\",\"address\":\"" + address + "\"}";
    }

    @Test
    @WithMockUser(username = "cust@example.com", roles = "CUSTOMER")
    void customer_canCreateProfile() throws Exception {
        mockMvc.perform(post("/api/customers/profile")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("John Doe", "1234567890", "1990-01-01", "123 Main St")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("John Doe"))
                .andExpect(jsonPath("$.phoneNumber").value("1234567890"));
    }

    @Test
    @WithMockUser(username = "cust@example.com", roles = "CUSTOMER")
    void customer_canGetProfile() throws Exception {
        mockMvc.perform(post("/api/customers/profile")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("John Doe", "1234567890", "1990-01-01", "123 Main St")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/customers/me"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("John Doe"));
    }

    @Test
    @WithMockUser(username = "cust@example.com", roles = "CUSTOMER")
    void customer_canUpdateProfile() throws Exception {
        mockMvc.perform(post("/api/customers/profile")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("Old Name", "1111111111", "1990-01-01", "Old Address")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/customers/me")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("New Name", "9999999999", "1991-02-02", "New Address")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.fullName").value("New Name"))
                .andExpect(jsonPath("$.phoneNumber").value("9999999999"))
                .andExpect(jsonPath("$.address").value("New Address"));
    }

    @Test
    @WithMockUser(username = "admin@example.com", roles = "ADMIN")
    void admin_cannotAccessCustomerEndpoints() throws Exception {
        mockMvc.perform(post("/api/customers/profile")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("John Doe", "1234567890", "1990-01-01", "123 Main St")))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "teller@example.com", roles = "TELLER")
    void teller_cannotAccessCustomerEndpoints() throws Exception {
        mockMvc.perform(get("/api/customers/me"))
                .andExpect(status().isForbidden());
    }

    @Test
    @WithMockUser(username = "cust@example.com", roles = "CUSTOMER")
    void invalidProfile_returnsBadRequest() throws Exception {
        mockMvc.perform(post("/api/customers/profile")
                .with(csrf())
                .contentType(MediaType.APPLICATION_JSON)
                .content(json("", "1234567890", "1990-01-01", "")))
                .andExpect(status().isBadRequest());
    }
}
