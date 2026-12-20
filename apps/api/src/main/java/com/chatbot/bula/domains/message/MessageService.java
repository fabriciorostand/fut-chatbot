package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.chat.ChatEntity;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.ChatRequestObservation;
import com.chatbot.bula.domains.chat.ChatService;
import com.chatbot.bula.domains.message.dtos.FirstMessageResult;
import com.chatbot.bula.domains.message.dtos.MessageRequest;
import com.chatbot.bula.domains.message.dtos.MessageResponse;
import com.chatbot.bula.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.mappers.MessageMapper;
import com.chatbot.bula.rag.LegalReferences;
import io.micrometer.observation.Observation;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.ChatClientResponse;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.messages.AssistantMessage;
import org.springframework.ai.chat.model.ChatResponse;
import org.springframework.ai.chat.model.Generation;
import org.springframework.ai.document.Document;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final ChatClient chatClient;
    private final ChatClient fileChatClient;
    private final ChatService chatService;
    private final MessageRepository messageRepository;
    private final MessageMapper messageMapper;
    private final ChatRequestObservation chatRequestObservation;
    private final LegalReferences legalReferences;
    private final UploadedFileService uploadedFileService;

    public Flux<MessageResponse> sendMessage(UUID chatId, MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        Flux<MessageResponse> stream = chatRequestObservation.beforeStream(chatRequest, () -> continueChat(chatId, context, request.fileIds()));

        return chatRequestObservation.untilStreamEnds(chatRequest, stream);
    }

    public FirstMessageResult sendFirstMessage(MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        FirstMessageResult result = chatRequestObservation.beforeStream(chatRequest, () -> startChat(context, request.fileIds()));

        return new FirstMessageResult(result.chatId(), chatRequestObservation.untilStreamEnds(chatRequest, result.stream()));
    }

    private Flux<MessageResponse> continueChat(UUID chatId, ChatRequestContext context, Set<UUID> fileIds) {
        ChatEntity chat = chatService.findById(chatId);
        List<UploadedFileEntity> files = uploadedFileService.findAllById(fileIds);
        context.setChatId(chat.getId());

        saveMessage(chat, MessageSender.USER, context.getQuestion(), files);

        return askAssistant(chat, context, files);
    }

    private FirstMessageResult startChat(ChatRequestContext context, Set<UUID> fileIds) {
        List<UploadedFileEntity> files = uploadedFileService.findAllById(fileIds);
        String title = titleFor(context.getQuestion(), fileIds);
        ChatEntity chat = chatService.save(title);
        context.setChatId(chat.getId());

        saveMessage(chat, MessageSender.USER, context.getQuestion(), files);

        Flux<MessageResponse> stream = askAssistant(chat, context, files);

        return new FirstMessageResult(chat.getId(), stream);
    }

    private String titleFor(String question, Set<UUID> fileIds) {
        if (question.isBlank()) {
            return chatService.generateTitle(uploadedFileService.excerptOf(fileIds));
        }

        return chatService.generateTitle(question);
    }

    private Flux<MessageResponse> askAssistant(ChatEntity chat, ChatRequestContext context, List<UploadedFileEntity> files) {
        Flux<ChatClientResponse> responses = promptFor(context.getQuestion(), files)
                .advisors(a -> a.param(ChatMemory.CONVERSATION_ID, chat.getId().toString()))
                .stream()
                .chatClientResponse();

        StringBuilder reply = context.getAnswer();

        return responses
                .doOnNext(response -> context.setDocuments(documentsOf(response)))
                .map(this::tokenOf)
                .filter(token -> !token.isEmpty())
                .doOnNext(reply::append)
                .doOnComplete(() ->  saveAssistantAnswer(chat, reply))
                .map(token -> new MessageResponse(token, List.of(), false))
                .concatWith(Mono.fromSupplier(() -> new MessageResponse("", legalReferences.citations(context.getDocuments()), true)));
    }

    private ChatClient.ChatClientRequestSpec promptFor(String question, List<UploadedFileEntity> files) {
        if (question.isBlank()) {
            return promptAbout(files);
        }

        return chatClient.prompt()
                .user(question);
    }

    private ChatClient.ChatClientRequestSpec promptAbout(List<UploadedFileEntity> files) {
        Set<UUID> fileIds = files.stream()
                .map(UploadedFileEntity::getId)
                .collect(Collectors.toSet());
        String names = files.stream()
                .map(UploadedFileEntity::getName)
                .collect(Collectors.joining(", "));

        return fileChatClient.prompt()
                .system(system -> system.param("files", uploadedFileService.excerptOf(fileIds)))
                .user(user -> user.param("names", names));
    }

    @SuppressWarnings("unchecked")
    private List<Document> documentsOf(ChatClientResponse response) {
        return (List<Document>) response.context()
                .getOrDefault(RetrievalAugmentationAdvisor.DOCUMENT_CONTEXT, List.of());
    }

    private String tokenOf(ChatClientResponse response) {
        return Optional.ofNullable(response.chatResponse())
                .map(ChatResponse::getResult)
                .map(Generation::getOutput)
                .map(AssistantMessage::getText)
                .orElse("");
    }

    private void saveAssistantAnswer(ChatEntity chat, StringBuilder reply) {
        if (reply.isEmpty()) {
            return;
        }

        saveMessage(chat, MessageSender.ASSISTANT, reply.toString(), List.of());
    }

    @Transactional(readOnly = true)
    public Page<MessageHistoryResponse> getHistoryByChat(UUID chatId, Pageable pageable) {
        chatService.findById(chatId);

        return messageRepository.findAllByChatId(chatId, pageable)
                .map(messageMapper::toResponse);
    }

    private void saveMessage(ChatEntity chat, MessageSender sender, String content, List<UploadedFileEntity> files) {
        MessageEntity entity = messageMapper.toEntity(chat, sender, content, files);

        messageRepository.save(entity);
    }

}
