package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.AssistantAnswerDTO;
import com.project.BankIt_backend.auth.LogoutService;
import com.project.BankIt_backend.common.exception.AssistantBusyException;
import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import com.project.BankIt_backend.common.exception.ConversationNotFoundException;
import com.project.BankIt_backend.security.ApplicationConfig;
import com.project.BankIt_backend.security.JwtService;
import com.project.BankIt_backend.security.SpringSecurity;
import com.project.BankIt_backend.user.User;
import com.project.BankIt_backend.user.UserRepository;
import com.project.BankIt_backend.user.UserService;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.web.servlet.WebMvcTest;
import org.springframework.context.annotation.Import;
import org.springframework.http.MediaType;
import org.springframework.security.core.authority.SimpleGrantedAuthority;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.test.web.servlet.request.RequestPostProcessor;

import java.util.UUID;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.*;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.*;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.*;

@WebMvcTest(AssistantController.class)
@Import({SpringSecurity.class, ApplicationConfig.class})
class AssistantControllerTest {

    private static final UUID CONVERSATION = UUID.randomUUID();
    private static final String MESSAGES = "/api/assistant/conversations/" + CONVERSATION + "/messages";

    @Autowired
    private MockMvc mvc;
    @MockitoBean
    private AssistantService assistantService;
    @MockitoBean
    private UserService userService;
    @MockitoBean
    private UserRepository userRepository;
    @MockitoBean
    private JwtService jwtService;
    @MockitoBean
    private LogoutService logoutService;

    @BeforeEach
    void logIn() {
        User asha = new User();
        asha.setUserId(42L);
        when(userService.getCurrentUser()).thenReturn(asha);
    }

    private RequestPostProcessor as(String role) {
        return user("asha").authorities(new SimpleGrantedAuthority(role));
    }

    private MockHttpServletRequestBuilder ask(String json) {
        return post(MESSAGES).with(as("CUSTOMER")).contentType(MediaType.APPLICATION_JSON).content(json);
    }

    @Test
    void customerGetsAnAnswer() throws Exception {
        when(assistantService.ask(42L, CONVERSATION, "hi")).thenReturn(new AssistantAnswerDTO("hello"));

        mvc.perform(ask("{\"message\":\"hi\",\"userId\":7}"))
                .andExpect(status().isOk())
                .andExpect(jsonPath("$.answer").value("hello"));
    }

    @Test
    void onlyCustomersCanUseIt() throws Exception {
        mvc.perform(get("/api/assistant/conversations")).andExpect(status().isForbidden());
        mvc.perform(get("/api/assistant/conversations").with(as("ADMIN"))).andExpect(status().isForbidden());
        verifyNoInteractions(assistantService);
    }

    @Test
    void emptyAndVeryLongQuestionsAreRefused() throws Exception {
        mvc.perform(ask("{\"message\":\"  \"}")).andExpect(status().isBadRequest())
                .andExpect(jsonPath("$.message").value("Enter a question"));
        mvc.perform(ask("{\"message\":\"" + "x".repeat(1001) + "\"}")).andExpect(status().isBadRequest());
        verifyNoInteractions(assistantService);
    }

    //every error has a code, because the website treats a 403 without one as "logged out"
    @Test
    void problemsHaveTheirOwnStatusAndCode() throws Exception {
        when(assistantService.ask(any(), any(), any()))
                .thenThrow(new AssistantUnavailableException("off"))
                .thenThrow(new AssistantBusyException("busy"))
                .thenThrow(new ConversationNotFoundException("Conversation not found"));

        mvc.perform(ask("{\"message\":\"hi\"}")).andExpect(status().isServiceUnavailable())
                .andExpect(jsonPath("$.code").value("ASSISTANT_UNAVAILABLE"));
        mvc.perform(ask("{\"message\":\"hi\"}")).andExpect(status().isTooManyRequests())
                .andExpect(jsonPath("$.code").value("ASSISTANT_BUSY"));
        mvc.perform(ask("{\"message\":\"hi\"}")).andExpect(status().isNotFound())
                .andExpect(jsonPath("$.code").value("CONVERSATION_NOT_FOUND"));
    }

    @Test
    void deleteWorksAndAWrongIdIsABadRequest() throws Exception {
        mvc.perform(delete("/api/assistant/conversations/" + CONVERSATION).with(as("CUSTOMER")))
                .andExpect(status().isNoContent());
        verify(assistantService).deleteConversation(42L, CONVERSATION);

        mvc.perform(delete("/api/assistant/conversations/1").with(as("CUSTOMER")))
                .andExpect(status().isBadRequest());
    }
}
