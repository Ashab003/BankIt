package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.ChatMessageDTO;
import com.project.BankIt_backend.common.exception.AssistantBusyException;
import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import com.sun.net.httpserver.HttpExchange;
import com.sun.net.httpserver.HttpServer;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;

import java.io.IOException;
import java.net.InetSocketAddress;
import java.nio.charset.StandardCharsets;
import java.time.Duration;
import java.time.LocalDate;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

//talks to a small real server instead of the AI service
class AssistantClientTest {

    private static final AssistantTokens TOKENS = new AssistantTokens("chat-token", "tool-token");
    private static final LocalDate TODAY = LocalDate.of(2026, 12, 30);

    private HttpServer server;
    private AssistantClient client;
    private int status = 200;
    private String answer = "{\"answer\":\"hello ₹\"}";
    private long delay = 0;
    private String received;

    @BeforeEach
    void startServer() throws IOException {
        server = HttpServer.create(new InetSocketAddress("127.0.0.1", 0), 0);
        server.createContext("/", this::handle);
        server.start();
        client = new AssistantClient("http://127.0.0.1:" + server.getAddress().getPort(), Duration.ofSeconds(1));
    }

    @AfterEach
    void stopServer() {
        server.stop(0);
    }

    private void handle(HttpExchange exchange) throws IOException {
        received = exchange.getRequestMethod() + " " + exchange.getRequestURI()
                + " " + exchange.getRequestHeaders().getFirst("Authorization")
                + " " + exchange.getRequestHeaders().getFirst("X-Tool-Token")
                + " " + new String(exchange.getRequestBody().readAllBytes(), StandardCharsets.UTF_8);
        try {
            Thread.sleep(delay);
        } catch (InterruptedException ex) {
            Thread.currentThread().interrupt();
        }
        byte[] body = answer.getBytes(StandardCharsets.UTF_8);
        exchange.getResponseHeaders().add("Content-Type", "application/json");
        exchange.sendResponseHeaders(status, status == 204 ? -1 : body.length);
        if (status != 204) exchange.getResponseBody().write(body);
        exchange.close();
    }

    @Test
    void sendsTheQuestionWithBothTokens() {
        assertThat(client.ask(TOKENS, "how \"much\"?", TODAY).answer()).isEqualTo("hello ₹");

        assertThat(received).startsWith("POST /v1/messages Bearer chat-token tool-token ")
                .contains("\"question\":\"how \\\"much\\\"?\"", "\"today\":\"2026-12-30\"");
    }

    @Test
    void readsAndDeletesMessagesWithoutTheToolToken() {
        answer = "[{\"role\":\"user\",\"text\":\"hi\"}]";
        assertThat(client.getMessages(TOKENS)).containsExactly(new ChatMessageDTO("user", "hi"));
        assertThat(received).startsWith("GET /v1/messages Bearer chat-token null");

        status = 204;
        client.deleteMessages(TOKENS);
        assertThat(received).startsWith("DELETE /v1/messages Bearer chat-token null");
    }

    @Test
    void theLimitOfTheProviderMeansBusy() {
        status = 429;
        assertThatThrownBy(() -> client.ask(TOKENS, "hi", TODAY)).isInstanceOf(AssistantBusyException.class);
    }

    @ParameterizedTest
    @CsvSource({"401, {}", "422, {}", "500, secret detail", "503, {}", "200, not json", "200, ''"})
    void everyOtherProblemMeansUnavailableWithoutDetails(int status, String answer) {
        this.status = status;
        this.answer = answer;

        assertThatThrownBy(() -> client.ask(TOKENS, "hi", TODAY))
                .isInstanceOf(AssistantUnavailableException.class)
                .hasMessageNotContaining("secret");
    }

    @Test
    void aSlowOrMissingServiceMeansUnavailable() {
        delay = 2000;
        assertThatThrownBy(() -> client.ask(TOKENS, "hi", TODAY)).isInstanceOf(AssistantUnavailableException.class);

        server.stop(0);
        assertThatThrownBy(() -> client.ask(TOKENS, "hi", TODAY)).isInstanceOf(AssistantUnavailableException.class);
    }
}
