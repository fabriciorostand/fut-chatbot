package com.chatbot.licita.domains.chat;

import com.chatbot.licita.domains.chat.dtos.ChatRequest;
import com.chatbot.licita.domains.chat.dtos.ChatResponse;
import com.chatbot.licita.exceptions.TitleGenerationException;
import com.chatbot.licita.mappers.ChatMapper;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;

import java.util.UUID;

@Service
@RequiredArgsConstructor
public class ChatService {

    private static final int TITLE_LIMIT = 80;

    private final ChatRepository chatRepository;
    private final ChatMapper chatMapper;
    private final ChatClient titleChatClient;

    public ChatResponse create(ChatRequest request) {
        return chatMapper.toResponse(save(request.title()));
    }

    public ChatEntity save(String title) {
        ChatEntity chat = chatMapper.toEntity(new ChatRequest(title));

        return chatRepository.save(chat);
    }

    public ChatResponse get(UUID chatId) {
        return chatMapper.toResponse(findById(chatId));
    }

    public Page<ChatResponse> list(Pageable pageable) {
        return chatRepository.findAll(pageable)
                .map(chatMapper::toResponse);
    }

    public ChatEntity findById(UUID chatId) {
        return chatRepository.findById(chatId)
                .orElseThrow(EntityNotFoundException::new);
    }

    public String generateTitle(String firstMessage) {
        String title = titleChatClient.prompt()
                .user(firstMessage)
                .call()
                .content();

        if (title == null || title.isBlank()) {
            throw new TitleGenerationException("A LLM não retornou um título válido");
        }

        return limited(title.strip());
    }

    private String limited(String title) {
        return title.substring(0, Math.min(title.length(), TITLE_LIMIT))
                .strip();
    }

}
