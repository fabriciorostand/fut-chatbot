package com.chatbot.bula.domains.message;

import com.chatbot.bula.domains.bidding.BiddingEntity;
import com.chatbot.bula.domains.chat.AnswerSources;
import com.chatbot.bula.domains.chat.ChatEntity;
import com.chatbot.bula.domains.chat.ChatRequestContext;
import com.chatbot.bula.domains.chat.ChatRequestObservation;
import com.chatbot.bula.domains.chat.ChatService;
import com.chatbot.bula.domains.message.bidding.BiddingAnswers;
import com.chatbot.bula.domains.message.classification.ClassifiedRequests;
import com.chatbot.bula.domains.message.classification.RequestCategory;
import com.chatbot.bula.domains.message.classification.RequestClassifier;
import com.chatbot.bula.domains.message.dtos.FirstMessageResult;
import com.chatbot.bula.domains.message.dtos.MessageRequest;
import com.chatbot.bula.domains.message.dtos.MessageResponse;
import com.chatbot.bula.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileService;
import com.chatbot.bula.mappers.MessageMapper;
import io.micrometer.observation.Observation;
import lombok.RequiredArgsConstructor;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import reactor.core.publisher.Flux;
import reactor.core.publisher.Mono;

import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.Objects;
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
    private final AnswerSources answerSources;
    private final UploadedFileService uploadedFileService;
    private final PromptTemplate missingNoticeTemplate;
    private final RequestClassifier requestClassifier;
    private final PromptTemplate unavailableRequestTemplate;
    private final BiddingAnswers biddingAnswers;
    private final FileQuestionAnswerer fileQuestionAnswerer;
    private final RequirementAnswerer requirementAnswerer;
    private final ComplianceAnswerer complianceAnswerer;
    private final TeamAnswerer teamAnswerer;
    private final ClauseAnswerer clauseAnswerer;
    private final InconsistencyAnswerer inconsistencyAnswerer;
    private final ChallengeAnswerer challengeAnswerer;
    private final CostAnswerer costAnswerer;
    private final RecommendationAnswerer recommendationAnswerer;
    private final ResultAnswerer resultAnswerer;
    private final CompanyQuestionAnswerer companyQuestionAnswerer;
    private final AnswerStream answerStream;

    public Flux<MessageResponse> sendMessage(UUID chatId, MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        Flux<MessageResponse> stream = chatRequestObservation.beforeStream(chatRequest, () -> continueChat(chatId, context, request));

        return chatRequestObservation.untilStreamEnds(chatRequest, stream);
    }

    public FirstMessageResult sendFirstMessage(MessageRequest request) {
        ChatRequestContext context = new ChatRequestContext(request.message());
        Observation chatRequest = chatRequestObservation.start(context);

        FirstMessageResult result = chatRequestObservation.beforeStream(chatRequest, () -> startChat(context, request.fileIds()));

        return new FirstMessageResult(result.chatId(), chatRequestObservation.untilStreamEnds(chatRequest, result.stream()));
    }

    private Flux<MessageResponse> continueChat(UUID chatId, ChatRequestContext context, MessageRequest request) {
        ChatEntity chat = chatService.findById(chatId);
        List<UploadedFileEntity> files = uploadedFileService.findAllById(request.fileIds());
        List<MessageEntity> lastMessages = messageRepository.findTop2ByChatIdOrderBySentAtDesc(chatId);
        context.setChatId(chat.getId());
        Optional<String> pendingQuestion = biddingAnswers.pendingQuestion(lastMessages, request.message());
        context.setQuestion(pendingQuestion.map(pending -> pending + " " + request.message()).orElse(request.message()));
        pendingQuestion.ifPresent(context::setResumedQuestion);

        boolean hasFiles = !files.isEmpty() || uploadedFileService.existsInChat(chatId);
        ClassifiedRequests requests = classify(context.getQuestion(), previousQuestionIn(lastMessages), previousAnswerIn(chat), hasFiles);

        saveMessage(chat, MessageSender.USER, request.message(), files);

        return askAssistant(chat, context, files, requests, previousBiddingIdsIn(lastMessages));
    }

    private FirstMessageResult startChat(ChatRequestContext context, Set<UUID> fileIds) {
        List<UploadedFileEntity> files = uploadedFileService.findAllById(fileIds);
        ClassifiedRequests requests = classify(context.getQuestion(), "", "", !files.isEmpty());
        String title = onlyPresentsFiles(files, requests)
                ? chatService.generateTitle(uploadedFileService.excerptOf(fileIds))
                : chatService.generateTitle(context.getQuestion());
        ChatEntity chat = chatService.save(title);
        context.setChatId(chat.getId());

        saveMessage(chat, MessageSender.USER, context.getQuestion(), files);

        Flux<MessageResponse> stream = askAssistant(chat, context, files, requests, List.of());

        return new FirstMessageResult(chat.getId(), stream);
    }

    private List<UploadedFileEntity> termsWithoutNotice(ChatEntity chat, List<UploadedFileEntity> files) {
        if (files.isEmpty()) {
            return List.of();
        }

        return uploadedFileService.linkTermsInChat(chat.getId());
    }

    private ClassifiedRequests classify(String question, String previousQuestion, String previousAnswer, boolean hasFiles) {
        if (question.isBlank()) {
            return new ClassifiedRequests(List.of());
        }

        return requestClassifier.classify(question, previousQuestion, previousAnswer, hasFiles);
    }

    private boolean onlyPresentsFiles(List<UploadedFileEntity> files, ClassifiedRequests requests) {
        return !files.isEmpty() && requests.hasNoDefinedRequest();
    }

    private Flux<MessageResponse> askAssistant(ChatEntity chat,
                                               ChatRequestContext context,
                                               List<UploadedFileEntity> files,
                                               ClassifiedRequests requests,
                                               List<UUID> previousBiddingIds) {
        List<UploadedFileEntity> termsWithoutNotice = termsWithoutNotice(chat, files);
        StringBuilder reply = context.getAnswer();

        return answerTo(context, files, requests, previousBiddingIds)
                .concatWith(missingNoticeWarning(termsWithoutNotice))
                .doOnNext(reply::append)
                .doOnComplete(() ->  saveAssistantAnswer(chat, reply, context.getBiddings()))
                .map(token -> new MessageResponse(token, List.of(), false))
                .concatWith(Mono.fromSupplier(() -> new MessageResponse("", answerSources.of(context), true)));
    }

    private Flux<String> answerTo(ChatRequestContext context,
                                  List<UploadedFileEntity> files,
                                  ClassifiedRequests requests,
                                  List<UUID> previousBiddingIds) {
        if (onlyPresentsFiles(files, requests)) {
            files.stream()
                    .map(UploadedFileEntity::getBidding)
                    .filter(Objects::nonNull)
                    .distinct()
                    .forEach(context.getBiddings()::add);

            return answerStream.tokensOf(promptAbout(files), context, context::setDocuments);
        }

        List<Flux<String>> answers = new ArrayList<>();

        if (requests.usesKnowledgeBase()) {
            String legalQuestion = requests.partAbout(RequestCategory.LEGAL, context.getQuestion());
            answers.add(answerStream.tokensOf(chatClient.prompt().user(legalQuestion), context, context::setDocuments));
        }

        if (requests.asksAboutFiles()) {
            String fileQuestion = requests.partAbout(RequestCategory.DOCUMENT_QUESTION, context.getQuestion());
            answers.add(fileQuestionAnswerer.answer(context, fileQuestion, files, previousBiddingIds));
        }

        if (requests.asksForRequirements()) {
            String requirementsQuestion = requests.partAbout(RequestCategory.REQUIREMENTS, context.getQuestion());
            answers.add(requirementAnswerer.answer(context, requirementsQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutCompliance()) {
            String complianceQuestion = requests.partAbout(RequestCategory.COMPLIANCE, context.getQuestion());
            answers.add(complianceAnswerer.answer(context, complianceQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutTeam()) {
            String teamQuestion = requests.partAbout(RequestCategory.TEAM, context.getQuestion());
            answers.add(teamAnswerer.answer(context, teamQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutClauses()) {
            String clausesQuestion = requests.partAbout(RequestCategory.CLAUSES_AND_RISKS, context.getQuestion());
            answers.add(clauseAnswerer.answer(context, clausesQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutInconsistencies()) {
            String inconsistenciesQuestion = requests.partAbout(RequestCategory.INCONSISTENCIES, context.getQuestion());
            answers.add(inconsistencyAnswerer.answer(context, inconsistenciesQuestion, files, previousBiddingIds));
        }

        if (requests.asksForChallenge()) {
            String challengeQuestion = requests.partAbout(RequestCategory.CHALLENGE, context.getQuestion());
            answers.add(challengeAnswerer.answer(context, challengeQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutCosts()) {
            String costsQuestion = requests.partAbout(RequestCategory.COSTS, context.getQuestion());
            answers.add(costAnswerer.answer(context, costsQuestion));
        }

        if (requests.asksForRecommendation()) {
            String recommendationQuestion = requests.partAbout(RequestCategory.RECOMMENDATION, context.getQuestion());
            answers.add(recommendationAnswerer.answer(context, recommendationQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutResults()) {
            String resultsQuestion = requests.partAbout(RequestCategory.PAST_RESULTS, context.getQuestion());
            answers.add(resultAnswerer.answer(context, resultsQuestion, files, previousBiddingIds));
        }

        if (requests.asksAboutCompany()) {
            String companyQuestion = requests.partAbout(RequestCategory.COMPANY_PROFILE, context.getQuestion());
            answers.add(companyQuestionAnswerer.answer(context, companyQuestion));
        }

        if (!requests.unavailable().isEmpty()) {
            answers.add(Flux.just(unavailableWarning(requests.unavailable())));
        }

        return answers.stream()
                .reduce((first, second) -> first.concatWith(Flux.just("\n\n")).concatWith(second))
                .orElseThrow();
    }

    private String previousQuestionIn(List<MessageEntity> lastMessages) {
        return lastMessages.stream()
                .filter(message -> message.getSender() == MessageSender.USER)
                .findFirst()
                .map(MessageEntity::getContent)
                .orElse("");
    }

    private String previousAnswerIn(ChatEntity chat) {
        return messageRepository.findFirstByChatIdAndSenderOrderBySentAtDesc(chat.getId(), MessageSender.ASSISTANT)
                .map(MessageEntity::getContent)
                .orElse("");
    }

    private String unavailableWarning(List<RequestCategory> unavailable) {
        String topics = unavailable.stream()
                .map(RequestCategory::getDescription)
                .collect(Collectors.joining("; "));

        return unavailableRequestTemplate.render(Map.of("topics", topics));
    }

    private List<UUID> previousBiddingIdsIn(List<MessageEntity> lastMessages) {
        return lastMessages.stream()
                .filter(message -> message.getSender() == MessageSender.ASSISTANT)
                .findFirst()
                .map(message -> messageRepository.findBiddingIdsByMessageId(message.getId()))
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

    private void saveAssistantAnswer(ChatEntity chat, StringBuilder reply, List<BiddingEntity> biddings) {
        if (reply.isEmpty()) {
            return;
        }

        MessageEntity entity = messageMapper.toEntity(chat, MessageSender.ASSISTANT, reply.toString(), List.of());
        entity.getBiddings().addAll(biddings);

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
