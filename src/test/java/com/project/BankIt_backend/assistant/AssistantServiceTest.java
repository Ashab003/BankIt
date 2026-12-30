package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.AssistantAnswerDTO;
import com.project.BankIt_backend.common.exception.AssistantBusyException;
import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import com.project.BankIt_backend.common.exception.ConversationNotFoundException;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;

import java.time.LocalDateTime;
import java.util.UUID;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.TimeUnit;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.*;

//real queries on a database in memory, the AI service is replaced
@DataJpaTest(properties = {
        "spring.jpa.database-platform=org.hibernate.dialect.H2Dialect",
        "spring.jpa.hibernate.ddl-auto=create-drop",
        "spring.jpa.show-sql=false",
        "DB_PASSWORD=unused",
        "MAIL_PASSWORD=unused",
        "JWT_SECRET=unused"
})
class AssistantServiceTest {

    private static final long ASHA = 1;
    private static final long RAVI = 2;

    @Autowired
    private AssistantConversationRepository repository;

    private final AssistantTokenService tokenService = mock(AssistantTokenService.class);
    private final AssistantClient client = mock(AssistantClient.class);
    private AssistantService service;

    @BeforeEach
    void createService() {
        service = new AssistantService(repository, tokenService, client);
        when(tokenService.createTokens(anyLong(), any())).thenReturn(new AssistantTokens("chat", "tool"));
        when(client.ask(any(), any(), any())).thenReturn(new AssistantAnswerDTO("hello"));
    }

    private UUID start(long userId) {
        return UUID.fromString(service.startConversation(userId).conversationId());
    }

    @Test
    void theTokensAreForTheLoggedInCustomer() {
        UUID conversation = start(ASHA);

        assertThat(service.ask(ASHA, conversation, "hi").answer()).isEqualTo("hello");
        verify(tokenService).createTokens(ASHA, conversation);
    }

    @Test
    void aConversationOfSomeoneElseIsNotFound() {
        UUID conversation = start(ASHA);

        assertThatThrownBy(() -> service.ask(RAVI, conversation, "hi"))
                .isInstanceOf(ConversationNotFoundException.class);
        assertThatThrownBy(() -> service.getMessages(RAVI, conversation))
                .isInstanceOf(ConversationNotFoundException.class);
        assertThatThrownBy(() -> service.deleteConversation(RAVI, conversation))
                .isInstanceOf(ConversationNotFoundException.class);
        assertThat(service.getConversations(RAVI)).isEmpty();
        assertThat(service.getConversations(ASHA)).hasSize(1);
        verifyNoInteractions(client, tokenService);
    }

    @Test
    void aConversationThatNeverExistedGivesTheSameError() {
        assertThatThrownBy(() -> service.ask(ASHA, UUID.randomUUID(), "hi"))
                .isInstanceOf(ConversationNotFoundException.class).hasMessage("Conversation not found");
    }

    @Test
    void afterSevenDaysAConversationIsGone() {
        UUID old = UUID.randomUUID();
        LocalDateTime eightDaysAgo = LocalDateTime.now().minusDays(8);
        repository.saveAndFlush(new AssistantConversation(old.toString(), ASHA, eightDaysAgo, eightDaysAgo));

        assertThat(service.getConversations(ASHA)).isEmpty();
        assertThatThrownBy(() -> service.getMessages(ASHA, old))
                .isInstanceOf(ConversationNotFoundException.class);

        start(ASHA);
        assertThat(repository.count()).isEqualTo(1);
    }

    @Test
    void thereIsALimitForConversations() {
        for (int i = 0; i < AssistantService.MAX_CONVERSATIONS; i++) {
            start(ASHA);
        }

        assertThatThrownBy(() -> start(ASHA)).isInstanceOf(InvalidRequestException.class);
        start(RAVI);
    }

    @Test
    void oneCustomerCanAskOnlyOneQuestionAtATime() {
        UUID conversation = start(ASHA);
        when(client.ask(any(), eq("first"), any())).thenAnswer(call -> {
            //while the first question is still running
            assertThatThrownBy(() -> service.ask(ASHA, conversation, "second"))
                    .isInstanceOf(AssistantBusyException.class);
            return new AssistantAnswerDTO("done");
        });

        assertThat(service.ask(ASHA, conversation, "first").answer()).isEqualTo("done");
        assertThat(service.ask(ASHA, conversation, "third").answer()).isEqualTo("hello");
    }

    @Test
    void afterAFailureTheCustomerCanAskAgain() {
        UUID conversation = start(ASHA);
        when(client.ask(any(), eq("fails"), any())).thenThrow(new AssistantUnavailableException("off"));

        //more often than there are places, so a place that is not given back would be noticed
        for (int i = 0; i < AssistantService.MAX_QUESTIONS_AT_ONCE + 1; i++) {
            assertThatThrownBy(() -> service.ask(ASHA, conversation, "fails"))
                    .isInstanceOf(AssistantUnavailableException.class);
        }
        assertThat(service.ask(ASHA, conversation, "works").answer()).isEqualTo("hello");
    }

    @Test
    void tooManyCustomersAtOnceAreAskedToWait() throws Exception {
        //without the database, because every thread would need its own transaction
        AssistantConversationRepository anyConversation = mock(AssistantConversationRepository.class);
        when(anyConversation.findByConversationIdAndUserIdAndLastUsedAtAfter(any(), any(), any()))
                .thenReturn(java.util.Optional.of(new AssistantConversation()));
        AssistantService busyService = new AssistantService(anyConversation, tokenService, client);

        int places = AssistantService.MAX_QUESTIONS_AT_ONCE;
        CountDownLatch allStarted = new CountDownLatch(places);
        CountDownLatch finish = new CountDownLatch(1);
        when(client.ask(any(), eq("slow"), any())).thenAnswer(call -> {
            allStarted.countDown();
            finish.await(5, TimeUnit.SECONDS);
            return new AssistantAnswerDTO("done");
        });

        try (ExecutorService threads = Executors.newFixedThreadPool(places)) {
            for (long user = 1; user <= places; user++) {
                long userId = user;
                threads.submit(() -> busyService.ask(userId, UUID.randomUUID(), "slow"));
            }
            assertThat(allStarted.await(5, TimeUnit.SECONDS)).isTrue();

            assertThatThrownBy(() -> busyService.ask(99L, UUID.randomUUID(), "one more"))
                    .isInstanceOf(AssistantBusyException.class);
            finish.countDown();
        }
        assertThat(busyService.ask(99L, UUID.randomUUID(), "now").answer()).isEqualTo("hello");
    }

    @Test
    void aConversationStaysInTheListUntilItsMessagesAreDeleted() {
        UUID conversation = start(ASHA);
        doThrow(new AssistantUnavailableException("off")).doNothing().when(client).deleteMessages(any());

        assertThatThrownBy(() -> service.deleteConversation(ASHA, conversation))
                .isInstanceOf(AssistantUnavailableException.class);
        assertThat(service.getConversations(ASHA)).hasSize(1);

        service.deleteConversation(ASHA, conversation);
        assertThat(service.getConversations(ASHA)).isEmpty();
    }
}
