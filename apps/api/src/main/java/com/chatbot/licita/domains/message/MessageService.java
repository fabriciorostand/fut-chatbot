package com.chatbot.licita.domains.message;

import com.chatbot.licita.domains.assistant.Assistant;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.BiddingRepository;
import com.chatbot.licita.domains.chat.AnswerSources;
import com.chatbot.licita.domains.chat.ChatEntity;
import com.chatbot.licita.domains.chat.ChatRequestContext;
import com.chatbot.licita.domains.chat.ChatRequestObservation;
import com.chatbot.licita.domains.chat.ChatService;
import com.chatbot.licita.domains.guard.InputGuard;
import com.chatbot.licita.domains.message.dtos.FirstMessageResult;
import com.chatbot.licita.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.licita.domains.message.dtos.MessageRequest;
import com.chatbot.licita.domains.message.dtos.MessageResponse;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileService;
import com.chatbot.licita.mappers.MessageMapper;
import io.micrometer.observation.Observation;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class MessageService {

    private final InputGuard inputGuard;
    private final Assistant assistant;
    private final ChatService chatService;
    private final MessageRepository messageRepository;
    private final MessageMapper messageMapper;
    private final ChatRequestObservation chatRequestObservation;
    private final AnswerSources answerSources;
    private final BiddingRepository biddingRepository;
    private final UploadedFileService uploadedFileService;
    private final PromptTemplate missingNoticeTemplate;
    private final PromptTemplate blockedMessageTemplate;

    public Flux<MessageResponse> sendMessage(UUID chatId, MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        Flux<MessageResponse> stream = chatRequestObservation.beforeStream(chatRequest, () -> continueChat(chatId, context, request));

        return chatRequestObservation.untilStreamEnds(chatRequest, stream);
    }

    public FirstMessageResult sendFirstMessage(MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        FirstMessageResult result = chatRequestObservation.beforeStream(chatRequest, () -> startChat(context, request));

        return new FirstMessageResult(result.chatId(), chatRequestObservation.untilStreamEnds(chatRequest, result.stream()));
    }

    private Flux<MessageResponse> continueChat(UUID chatId, ChatRequestContext context, MessageRequest request) {
        ChatEntity chat = chatService.findById(chatId);
        context.setChatId(chatId);

        if (inputGuard.blocks(request.message())) {
            return refuse(context);
        }

        List<UploadedFileEntity> files = uploadedFileService.findAllById(request.fileIds());
        List<BiddingEntity> previousBiddings = biddingsOfLastAnswer(chatId);

        saveMessage(chat, MessageSender.USER, request.message(), files);

        return askAssistant(chat, context, files, previousBiddings);
    }

    private FirstMessageResult startChat(ChatRequestContext context, MessageRequest request) {
        if (inputGuard.blocks(request.message())) {
            return new FirstMessageResult(null, refuse(context));
        }

        List<UploadedFileEntity> files = uploadedFileService.findAllById(request.fileIds());
        String subject = request.message().isBlank() ? uploadedFileService.excerptOf(request.fileIds()) : request.message();
        ChatEntity chat = chatService.save(chatService.generateTitle(subject));
        context.setChatId(chat.getId());

        saveMessage(chat, MessageSender.USER, request.message(), files);

        return new FirstMessageResult(chat.getId(), askAssistant(chat, context, files, List.of()));
    }

    private Flux<MessageResponse> refuse(ChatRequestContext context) {
        String refusal = blockedMessageTemplate.render();
        context.getAnswer().append(refusal);

        return Flux.just(MessageResponse.text(refusal), MessageResponse.finished(List.of()));
    }

    private Flux<MessageResponse> askAssistant(ChatEntity chat,
                                               ChatRequestContext context,
                                               List<UploadedFileEntity> files,
                                               List<BiddingEntity> previousBiddings) {
        List<UploadedFileEntity> termsWithoutNotice = termsWithoutNotice(chat, files);
        context.setAvailableBiddings(uploadedFileService.biddingsInChat(chat.getId()));

        Flux<MessageResponse> progress = context.progressSteps()
                .map(MessageResponse::progress);
        Flux<MessageResponse> answer = assistant.answer(context, files, previousBiddings)
                .concatWith(missingNoticeWarning(termsWithoutNotice))
                .doOnNext(context.getAnswer()::append)
                .doOnComplete(() -> saveAssistantAnswer(chat, context))
                .doOnComplete(context::finishProgress)
                .map(MessageResponse::text);

        return Flux.merge(progress, answer)
                .concatWith(Mono.fromSupplier(() -> MessageResponse.finished(answerSources.of(context))));
    }

    private List<UploadedFileEntity> termsWithoutNotice(ChatEntity chat, List<UploadedFileEntity> files) {
        if (files.isEmpty()) {
            return List.of();
        }

        return uploadedFileService.linkTermsInChat(chat.getId());
    }

    private List<BiddingEntity> biddingsOfLastAnswer(UUID chatId) {
        return messageRepository.findFirstByChatIdAndSenderOrderBySentAtDesc(chatId, MessageSender.ASSISTANT)
                .map(answer -> messageRepository.findBiddingIdsByMessageId(answer.getId()))
                .map(biddingRepository::findAllById)
                .orElse(List.of());
    }

    private Flux<String> missingNoticeWarning(List<UploadedFileEntity> termsWithoutNotice) {
        if (termsWithoutNotice.isEmpty()) {
            return Flux.empty();
        }

        String names = termsWithoutNotice.stream()
                .map(UploadedFileEntity::getName)
                .collect(Collectors.joining(", "));

        return Flux.just("\n\n" + missingNoticeTemplate.render(Map.of("names", names)));
    }

    private void saveAssistantAnswer(ChatEntity chat, ChatRequestContext context) {
        if (context.getAnswer().isEmpty()) {
            return;
        }

        MessageEntity entity = messageMapper.toEntity(chat, MessageSender.ASSISTANT, context.getAnswer().toString(), List.of());
        entity.getBiddings().addAll(context.getBiddings());

        messageRepository.save(entity);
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
