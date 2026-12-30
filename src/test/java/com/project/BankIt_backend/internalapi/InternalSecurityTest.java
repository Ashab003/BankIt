package com.project.BankIt_backend.internalapi;

import com.project.BankIt_backend.assistant.AssistantTokenService;
import com.project.BankIt_backend.assistant.AssistantTokens;
import com.project.BankIt_backend.auth.LogoutService;
import com.project.BankIt_backend.auth.Token;
import com.project.BankIt_backend.auth.TokenRepository;
import com.project.BankIt_backend.internalapi.dto.AssistantAccountDTO;
import com.project.BankIt_backend.internalapi.dto.Direction;
import com.project.BankIt_backend.internalapi.dto.TransactionFilter;
import com.project.BankIt_backend.security.ApplicationConfig;
import com.project.BankIt_backend.security.JwtService;
import com.project.BankIt_backend.security.SpringSecurity;
import com.project.BankIt_backend.transaction.TransactionController;
import com.project.BankIt_backend.transaction.TransactionService;
import com.project.BankIt_backend.user.Role;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.user.UserRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.data.redis.core.StringRedisTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;

import java.math.BigDecimal;
import java.security.KeyPairGenerator;
import java.time.LocalDate;
import java.util.Base64;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

//both sets of security rules together: the login token opens only /api, the tool token only /internal
@WebMvcTest({InternalDataController.class, TransactionController.class})
@Import({SpringSecurity.class, InternalSecurityConfig.class, ApplicationConfig.class,
        JwtService.class, AssistantTokenService.class})
class InternalSecurityTest {

    private static final String SERVICE_KEY = "test-service-key";

    @DynamicPropertySource
    static void keys(DynamicPropertyRegistry registry) throws Exception {
        KeyPairGenerator generator = KeyPairGenerator.getInstance("RSA");
        generator.initialize(2048);
        String privateKey = Base64.getEncoder()
                .encodeToString(generator.generateKeyPair().getPrivate().getEncoded());

        registry.add("application.assistant.private-key", () -> privateKey);
        registry.add("application.assistant.service-key", () -> SERVICE_KEY);
        registry.add("application.security.jwt.secret-key",
                () -> Base64.getEncoder().encodeToString("only-for-tests-0123456789-0123456789".getBytes()));
    }

    @Autowired
    private MockMvc mvc;
    @Autowired
    private AssistantTokenService tokenService;
    @Autowired
    private JwtService jwtService;

    @MockitoBean
    private InternalDataService internalDataService;
    @MockitoBean
    private TransactionService transactionService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private TokenRepository tokenRepository;
    @MockitoBean
    private StringRedisTemplate redisTemplate;
    @MockitoBean
    private LogoutService logoutService;

    private User customer;
    private AssistantTokens tokens;

    @BeforeEach
    void createCustomer() {
        customer = user("CUSTOMER", "ACTIVE");
        tokens = tokenService.createTokens(42, UUID.randomUUID());
    }

    private User user(String roleName, String status) {
        Role role = new Role();
        role.setRoleName(roleName);

        User user = new User();
        user.setUserId(42L);
        user.setUsername("asha");
        user.setStatus(status);
        user.getRoles().add(role);

        when(userRepository.findByUserId(42L)).thenReturn(Optional.of(user));
        when(userRepository.findByUsername("asha")).thenReturn(Optional.of(user));
        return user;
    }

    private MockHttpServletRequestBuilder accounts(String token) {
        return get("/internal/ai/accounts")
                .header("X-Service-Key", SERVICE_KEY)
                .header("Authorization", "Bearer " + token);
    }

    @Test
    void toolTokenGivesTheDataOfItsCustomer() throws Exception {
        when(internalDataService.getAccounts(42L)).thenReturn(List.of(
                new AssistantAccountDTO("7890", new BigDecimal("10.50"), "INR", "ACTIVE")));

        mvc.perform(accounts(tokens.toolToken()))
                .andExpect(status().isOk())
                .andExpect(content().json(
                        "[{\"account_ending\":\"7890\",\"balance\":\"10.50\",\"currency\":\"INR\",\"status\":\"ACTIVE\"}]",
                        org.springframework.test.json.JsonCompareMode.STRICT));
    }

    @Test
    void aUserIdInTheRequestIsIgnored() throws Exception {
        mvc.perform(accounts(tokens.toolToken()).param("userId", "7")).andExpect(status().isOk());

        verify(internalDataService).getAccounts(42L);
        verifyNoMoreInteractions(internalDataService);
    }

    @Test
    void filtersAreReadFromTheRequest() throws Exception {
        mvc.perform(get("/internal/ai/transactions?fromDate=2026-12-01&minAmount=500.50&direction=SENT&sort=LARGEST&limit=5")
                        .header("X-Service-Key", SERVICE_KEY)
                        .header("Authorization", "Bearer " + tokens.toolToken()))
                .andExpect(status().isOk());

        verify(internalDataService).findTransactions(42L, new TransactionFilter(
                LocalDate.of(2026, 12, 1), null, new BigDecimal("500.50"),
                Direction.SENT, null, null, TransactionFilter.Sort.LARGEST, 5));
    }

    @Test
    void aWrongFilterIsABadRequest() throws Exception {
        mvc.perform(get("/internal/ai/transactions?direction=SIDEWAYS")
                        .header("X-Service-Key", SERVICE_KEY)
                        .header("Authorization", "Bearer " + tokens.toolToken()))
                .andExpect(status().isBadRequest());
    }

    @Test
    void theServiceKeyIsNeeded() throws Exception {
        String token = "Bearer " + tokens.toolToken();

        mvc.perform(get("/internal/ai/accounts").header("Authorization", token))
                .andExpect(status().isUnauthorized());
        mvc.perform(get("/internal/ai/accounts").header("Authorization", token)
                        .header("X-Service-Key", "wrong"))
                .andExpect(status().isUnauthorized());
        verifyNoInteractions(internalDataService);
    }

    @Test
    void theServiceKeyAloneIsNotEnough() throws Exception {
        mvc.perform(get("/internal/ai/accounts").header("X-Service-Key", SERVICE_KEY))
                .andExpect(status().isUnauthorized());
        mvc.perform(accounts("garbage")).andExpect(status().isUnauthorized());
    }

    @Test
    void theChatTokenDoesNotOpenTheData() throws Exception {
        mvc.perform(accounts(tokens.chatToken())).andExpect(status().isUnauthorized());
        verifyNoInteractions(internalDataService);
    }

    @Test
    void theLoginTokenDoesNotOpenInternalEndpoints() throws Exception {
        mvc.perform(accounts(login())).andExpect(status().isUnauthorized());
        verifyNoInteractions(internalDataService);
    }

    @Test
    void theToolTokenDoesNotWorkAsALogin() throws Exception {
        login(); //the login itself is valid
        mvc.perform(get("/api/transactions/my-transactions")
                        .header("Authorization", "Bearer " + tokens.toolToken()))
                .andExpect(status().isForbidden());
        verifyNoInteractions(transactionService);
    }

    @Test
    void theNormalLoginStillWorks() throws Exception {
        mvc.perform(get("/api/transactions/my-transactions").header("Authorization", "Bearer " + login()))
                .andExpect(status().isOk());
        verify(transactionService).getAllTransactions(0, 10);
    }

    @Test
    void deletedUsersAndAdminsAreRefused() throws Exception {
        user("CUSTOMER", "DELETED");
        mvc.perform(accounts(tokens.toolToken())).andExpect(status().isUnauthorized());

        user("ADMIN", "ACTIVE");
        mvc.perform(accounts(tokens.toolToken())).andExpect(status().isUnauthorized());
    }

    @Test
    void nothingCanBeWritten() throws Exception {
        mvc.perform(post("/internal/ai/accounts")
                        .header("X-Service-Key", SERVICE_KEY)
                        .header("Authorization", "Bearer " + tokens.toolToken()))
                .andExpect(status().isMethodNotAllowed());
    }

    private String login() {
        String token = jwtService.generateToken(customer);
        when(tokenRepository.findByToken(any()))
                .thenReturn(Optional.of(Token.builder().token(token).build()));
        return token;
    }
}
