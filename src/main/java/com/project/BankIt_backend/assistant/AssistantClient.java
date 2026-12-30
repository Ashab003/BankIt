package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.AssistantAnswerDTO;
import com.project.BankIt_backend.assistant.dto.ChatMessageDTO;
import com.project.BankIt_backend.common.exception.AssistantBusyException;
import com.project.BankIt_backend.common.exception.AssistantUnavailableException;
import lombok.extern.slf4j.Slf4j;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.core.ParameterizedTypeReference;
import org.springframework.http.MediaType;
import org.springframework.http.client.JdkClientHttpRequestFactory;
import org.springframework.stereotype.Component;
import org.springframework.web.client.HttpClientErrorException;
import org.springframework.web.client.RestClient;
import org.springframework.web.client.RestClientException;

import java.net.http.HttpClient;
import java.time.Duration;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.function.Supplier;

//the only class that talks to the AI service. Every problem there becomes one clear exception,
//so it can never disturb the rest of the bank
@Component
@Slf4j
public class AssistantClient {

    //the AI service itself stops after 45 seconds
    private static final Duration ANSWER_TIMEOUT = Duration.ofSeconds(60);

    private static final String TOOL_TOKEN_HEADER = "X-Tool-Token";

    private final RestClient restClient;

    @Autowired
    public AssistantClient(@Value("${application.assistant.url}") String url) {
        this(url, ANSWER_TIMEOUT);
    }

    AssistantClient(String url, Duration answerTimeout) {

        //HTTP/1.1, because the Python server does not support HTTP/2
        HttpClient httpClient = HttpClient.newBuilder()
                .version(HttpClient.Version.HTTP_1_1)
                .connectTimeout(Duration.ofSeconds(3))
                .build();

        JdkClientHttpRequestFactory requestFactory = new JdkClientHttpRequestFactory(httpClient);
        requestFactory.setReadTimeout(answerTimeout);

        this.restClient = RestClient.builder().baseUrl(url).requestFactory(requestFactory).build();
    }

    public AssistantAnswerDTO ask(AssistantTokens tokens, String question, LocalDate today) {
        return call(() -> restClient.post()
                .uri("/v1/messages")
                .headers(headers -> headers.setBearerAuth(tokens.chatToken()))
                .header(TOOL_TOKEN_HEADER, tokens.toolToken())
                .contentType(MediaType.APPLICATION_JSON)
                .body(Map.of("question", question, "today", today.toString()))
                .retrieve()
                .body(AssistantAnswerDTO.class));
    }

    public List<ChatMessageDTO> getMessages(AssistantTokens tokens) {
        return call(() -> restClient.get()
                .uri("/v1/messages")
                .headers(headers -> headers.setBearerAuth(tokens.chatToken()))
                .retrieve()
                .body(new ParameterizedTypeReference<List<ChatMessageDTO>>() {
                }));
    }

    public void deleteMessages(AssistantTokens tokens) {
        call(() -> restClient.delete()
                .uri("/v1/messages")
                .headers(headers -> headers.setBearerAuth(tokens.chatToken()))
                .retrieve()
                .toBodilessEntity());
    }

    private <T> T call(Supplier<T> request) {
        try {
            T answer = request.get();
            if (answer != null) {
                return answer;
            }
            log.error("The AI service sent an empty answer");
        } catch (HttpClientErrorException.TooManyRequests ex) {
            throw new AssistantBusyException("The assistant is busy. Please try again in a minute.");
        } catch (RestClientException ex) {
            //only the type, the message can contain what the customer wrote
            log.error("The AI service failed: {}", ex.getClass().getSimpleName());
        }
        throw new AssistantUnavailableException("The assistant is not available right now. Please try again later.");
    }
}
