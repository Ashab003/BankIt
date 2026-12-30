package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.AssistantAnswerDTO;
import com.project.BankIt_backend.assistant.dto.ChatMessageDTO;
import com.project.BankIt_backend.assistant.dto.ConversationResponseDTO;
import com.project.BankIt_backend.common.exception.AssistantBusyException;
import com.project.BankIt_backend.common.exception.ConversationNotFoundException;
import com.project.BankIt_backend.common.exception.InvalidRequestException;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;

import java.time.Duration;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.Semaphore;

//no method here is @Transactional: an answer takes seconds, and a database transaction must not stay open that long
@Service
@RequiredArgsConstructor
public class AssistantService {

    //the AI service forgets a conversation after the same time
    static final Duration LIFETIME = Duration.ofDays(7);
    static final int MAX_CONVERSATIONS = 20;

    //a waiting question can keep one database connection, and the AI service needs another one to
    //read the data. The pool has 10, so the rest of the bank always has some left
    static final int MAX_QUESTIONS_AT_ONCE = 4;

    private final AssistantConversationRepository conversationRepository;
    private final AssistantTokenService tokenService;
    private final AssistantClient assistantClient;

    private final Semaphore freePlaces = new Semaphore(MAX_QUESTIONS_AT_ONCE);
    private final Set<Long> usersWaiting = ConcurrentHashMap.newKeySet();

    public ConversationResponseDTO startConversation(Long userId) {

        conversationRepository.deleteExpired(userId, oldestAllowed());

        if (getConversations(userId).size() >= MAX_CONVERSATIONS) {
            throw new InvalidRequestException("You have too many conversations. Please delete one first");
        }

        LocalDateTime now = LocalDateTime.now();
        return toResponse(conversationRepository.save(
                new AssistantConversation(UUID.randomUUID().toString(), userId, now, now)));
    }

    public List<ConversationResponseDTO> getConversations(Long userId) {
        return conversationRepository
                .findByUserIdAndLastUsedAtAfterOrderByLastUsedAtDesc(userId, oldestAllowed())
                .stream()
                .map(this::toResponse)
                .toList();
    }

    public AssistantAnswerDTO ask(Long userId, UUID conversationId, String question) {

        AssistantConversation conversation = findOwn(userId, conversationId);

        //one question at a time, two answers in the same conversation would overwrite each other
        if (!usersWaiting.add(userId)) {
            throw new AssistantBusyException("Please wait for the answer to your last question.");
        }
        try {
            if (!freePlaces.tryAcquire()) {
                throw new AssistantBusyException("The assistant is busy. Please try again in a minute.");
            }
            try {
                AssistantAnswerDTO answer = assistantClient.ask(
                        tokenService.createTokens(userId, conversationId), question, LocalDate.now());

                conversation.setLastUsedAt(LocalDateTime.now());
                conversationRepository.save(conversation);
                return answer;
            } finally {
                freePlaces.release();
            }
        } finally {
            usersWaiting.remove(userId);
        }
    }

    public List<ChatMessageDTO> getMessages(Long userId, UUID conversationId) {
        findOwn(userId, conversationId);
        return assistantClient.getMessages(tokenService.createTokens(userId, conversationId));
    }

    public void deleteConversation(Long userId, UUID conversationId) {

        AssistantConversation conversation = findOwn(userId, conversationId);

        //the messages first. If that fails, the conversation stays in the list and can be deleted again
        assistantClient.deleteMessages(tokenService.createTokens(userId, conversationId));
        conversationRepository.delete(conversation);
    }

    //the same error for "does not exist" and "belongs to someone else"
    private AssistantConversation findOwn(Long userId, UUID conversationId) {
        return conversationRepository
                .findByConversationIdAndUserIdAndLastUsedAtAfter(
                        conversationId.toString(), userId, oldestAllowed())
                .orElseThrow(() -> new ConversationNotFoundException("Conversation not found"));
    }

    private LocalDateTime oldestAllowed() {
        return LocalDateTime.now().minus(LIFETIME);
    }

    private ConversationResponseDTO toResponse(AssistantConversation conversation) {
        return new ConversationResponseDTO(
                conversation.getConversationId(),
                conversation.getCreatedAt(),
                conversation.getLastUsedAt()
        );
    }
}
