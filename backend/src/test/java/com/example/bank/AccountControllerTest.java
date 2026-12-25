package com.example.bank;

import static com.jayway.jsonpath.JsonPath.read;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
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
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AccountControllerTest {

    @Autowired
    private MockMvc mockMvc;

    @Autowired
    private AccountRepository accountRepository;

    @Autowired
    private TransactionRecordRepository transactionRepository;

    @Autowired
    private CustomerRepository customerRepository;

    @Autowired
    private AppUserRepository appUserRepository;

    @BeforeEach
    void setUp() {
        transactionRepository.deleteAll();
        accountRepository.deleteAll();
        customerRepository.deleteAll();
        appUserRepository.deleteAll();
    }

    private void createCustomer(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.CUSTOMER);
        user.setEnabled(true);
        appUserRepository.save(user);

        Customer customer = new Customer();
        customer.setAppUser(user);
        customer.setFullName("John Doe");
        customer.setPhoneNumber("1234567890");
        customer.setDateOfBirth(java.time.LocalDate.of(1990, 1, 1));
        customer.setAddress("123 Main St");
        customer.setCreatedAt(java.time.LocalDateTime.now());
        customer.setUpdatedAt(java.time.LocalDateTime.now());
        customerRepository.save(customer);
    }

    private void createManager(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.MANAGER);
        user.setEnabled(true);
        appUserRepository.save(user);
    }

    private void createTeller(String email) {
        AppUser user = new AppUser();
        user.setEmail(email);
        user.setRole(AppUser.Role.TELLER);
        user.setEnabled(true);
        appUserRepository.save(user);
    }

    private Long applyAsCustomer(String email, String body) throws Exception {
        String content = mockMvc.perform(post("/api/accounts/apply")
                .with(csrf())
                .with(user(email).roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content(body))
                .andExpect(status().isOk())
                .andReturn().getResponse().getContentAsString();
        Object idObj = read(content, "$.id");
        return idObj instanceof Number ? ((Number) idObj).longValue() : Long.valueOf(idObj.toString());
    }

    @Test
    void customer_canApplyForAccount() throws Exception {
        createCustomer("cust@example.com");

        Long id = applyAsCustomer("cust@example.com",
                "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(get("/api/accounts/me")
                .with(user("cust@example.com").roles("CUSTOMER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$[0].accountType").value("SAVINGS"))
                .andExpect(jsonPath("$[0].status").value("PENDING"))
                .andExpect(jsonPath("$[0].accountNumber").exists())
                .andExpect(jsonPath("$[0].customerName").value("John Doe"));
    }

    @Test
    void customer_cannotListAllAccounts() throws Exception {
        createCustomer("cust@example.com");

        mockMvc.perform(get("/api/accounts")
                .with(user("cust@example.com").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void customer_cannotFreezeAccount() throws Exception {
        createCustomer("cust@example.com");

        mockMvc.perform(put("/api/accounts/1/freeze")
                .with(csrf())
                .with(user("cust@example.com").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void customer_cannotApproveAccount() throws Exception {
        createCustomer("cust@example.com");

        mockMvc.perform(put("/api/accounts/1/approve")
                .with(csrf())
                .with(user("cust@example.com").roles("CUSTOMER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void teller_cannotApproveOrActivateAccount() throws Exception {
        createCustomer("cust@example.com");
        createTeller("teller@example.com");

        mockMvc.perform(put("/api/accounts/1/approve")
                .with(csrf())
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isForbidden());

        mockMvc.perform(put("/api/accounts/1/activate")
                .with(csrf())
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void manager_canListAllAndPending() throws Exception {
        createCustomer("cust@example.com");
        createManager("manager@example.com");
        createTeller("teller@example.com");
        applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");
        applyAsCustomer("cust@example.com", "{\"accountType\":\"CURRENT\",\"initialDeposit\":500.00}");

        mockMvc.perform(get("/api/accounts")
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/accounts/pending")
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(2));

        mockMvc.perform(get("/api/accounts")
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isOk());

        mockMvc.perform(get("/api/accounts/pending")
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isForbidden());
    }

    @Test
    void admin_canListAllAccounts() throws Exception {
        createCustomer("cust@example.com");
        AppUser admin = new AppUser();
        admin.setEmail("admin@example.com");
        admin.setRole(AppUser.Role.ADMIN);
        admin.setEnabled(true);
        appUserRepository.save(admin);
        applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(get("/api/accounts")
                .with(user("admin@example.com").roles("ADMIN")))
                .andExpect(status().isOk());
    }

    @Test
    void manager_canApproveActivateAndReject() throws Exception {
        createCustomer("cust@example.com");
        createManager("manager@example.com");
        Long id = applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(put("/api/accounts/{id}/approve", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("APPROVED"))
                .andExpect(jsonPath("$.approvedBy").value("manager@example.com"));

        mockMvc.perform(put("/api/accounts/{id}/activate", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));

        mockMvc.perform(get("/api/accounts/pending")
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$").isArray())
                .andExpect(jsonPath("$.length()").value(0));

        Long rejectedId = applyAsCustomer("cust@example.com", "{\"accountType\":\"CURRENT\",\"initialDeposit\":500.00}");
        mockMvc.perform(put("/api/accounts/{id}/reject", rejectedId)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"rejectionReason\":\"Incomplete documents\"}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("REJECTED"))
                .andExpect(jsonPath("$.rejectionReason").value("Incomplete documents"));
    }

    @Test
    void manager_cannotApproveNonPending() throws Exception {
        createCustomer("cust@example.com");
        createManager("manager@example.com");
        Long id = applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(put("/api/accounts/{id}/approve", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/accounts/{id}/approve", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void teller_canFreezeAndUnfreeze() throws Exception {
        createCustomer("cust@example.com");
        createManager("manager@example.com");
        createTeller("teller@example.com");
        Long id = applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(put("/api/accounts/{id}/approve", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/accounts/{id}/activate", id)
                .with(csrf())
                .with(user("manager@example.com").roles("MANAGER")))
                .andExpect(status().isOk());

        mockMvc.perform(put("/api/accounts/{id}/freeze", id)
                .with(csrf())
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("FROZEN"));

        mockMvc.perform(put("/api/accounts/{id}/unfreeze", id)
                .with(csrf())
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.status").value("ACTIVE"));
    }

    @Test
    void freezeRejectsNonActive() throws Exception {
        createCustomer("cust@example.com");
        createTeller("teller@example.com");
        Long id = applyAsCustomer("cust@example.com", "{\"accountType\":\"SAVINGS\",\"initialDeposit\":1000.00}");

        mockMvc.perform(put("/api/accounts/{id}/freeze", id)
                .with(csrf())
                .with(user("teller@example.com").roles("TELLER")))
                .andExpect(status().isBadRequest());
    }

    @Test
    void invalidApplication_returnsBadRequest() throws Exception {
        createCustomer("cust@example.com");

        mockMvc.perform(post("/api/accounts/apply")
                .with(csrf())
                .with(user("cust@example.com").roles("CUSTOMER"))
                .contentType(MediaType.APPLICATION_JSON)
                .content("{\"accountType\":\"SAVINGS\",\"initialDeposit\":-100}"))
                .andExpect(status().isBadRequest());
    }
}
