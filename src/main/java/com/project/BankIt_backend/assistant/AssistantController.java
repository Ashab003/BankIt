package com.project.BankIt_backend.assistant;

import com.project.BankIt_backend.assistant.dto.AssistantAnswerDTO;
import com.project.BankIt_backend.assistant.dto.AssistantQuestionDTO;
import com.project.BankIt_backend.assistant.dto.ChatMessageDTO;
import com.project.BankIt_backend.assistant.dto.ConversationResponseDTO;
import com.project.BankIt_backend.user.UserService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.*;

import java.util.List;
import java.util.UUID;

//the chat for customers. The user always comes from the login, admins have no account to ask about
@RestController
@RequestMapping("/api/assistant/conversations")
@PreAuthorize("hasAuthority('CUSTOMER')")
@RequiredArgsConstructor
public class AssistantController {

    private final AssistantService assistantService;
    private final UserService userService;

    @PostMapping
    public ConversationResponseDTO start() {
        return assistantService.startConversation(currentUserId());
    }

    @GetMapping
    public List<ConversationResponseDTO> list() {
        return assistantService.getConversations(currentUserId());
    }

    @PostMapping("/{conversationId}/messages")
    public AssistantAnswerDTO ask(
            @PathVariable UUID conversationId,
            @Valid @RequestBody AssistantQuestionDTO question) {
        return assistantService.ask(currentUserId(), conversationId, question.message());
    }

    @GetMapping("/{conversationId}/messages")
    public List<ChatMessageDTO> messages(@PathVariable UUID conversationId) {
        return assistantService.getMessages(currentUserId(), conversationId);
    }

    @DeleteMapping("/{conversationId}")
    public ResponseEntity<Void> delete(@PathVariable UUID conversationId) {
        assistantService.deleteConversation(currentUserId(), conversationId);
        return ResponseEntity.noContent().build();
    }

    private Long currentUserId() {
        return userService.getCurrentUser().getUserId();
    }
}
