package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.langfuse.LlmCall;
import com.chatbot.bula.domains.uploadedfile.chunk.ChunkFormatter;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkRetriever;
import com.chatbot.bula.rag.OriginalQuestion;
import com.chatbot.bula.rag.RetrievalOrderJoiner;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
public class FileQuestionConfig {

    @Value("classpath:ai/prompts/file-question-system.st")
    private Resource systemPrompt;

    @Value("classpath:ai/prompts/file-question.st")
    private Resource questionPrompt;

    @Value("classpath:ai/prompts/file-question-subject.st")
    private Resource subjectPrompt;

    @Value("classpath:ai/prompts/missing-file.st")
    private Resource missingFilePrompt;

    @Value("classpath:ai/prompts/bidding-mention.st")
    private Resource biddingMentionPrompt;

    @Value("classpath:ai/prompts/bidding-choice.st")
    private Resource biddingChoicePrompt;

    @Bean
    public ChatClient fileQuestionChatClient(ChatClient.Builder builder,
                                             ChatMemory chatMemory,
                                             OriginalQuestion originalQuestion,
                                             CompressionQueryTransformer fileQuestionSubject,
                                             FileChunkRetriever fileChunkRetriever,
                                             RetrievalOrderJoiner retrievalOrderJoiner,
                                             ChunkFormatter chunkFormatter) {
        ContextualQueryAugmenter queryAugmenter = ContextualQueryAugmenter.builder()
                .allowEmptyContext(true)
                .documentFormatter(chunkFormatter)
                .promptTemplate(new PromptTemplate(questionPrompt))
                .build();

        RetrievalAugmentationAdvisor ragAdvisor = RetrievalAugmentationAdvisor.builder()
                .queryTransformers(originalQuestion, fileQuestionSubject)
                .documentRetriever(fileChunkRetriever)
                .documentJoiner(retrievalOrderJoiner)
                .queryAugmenter(queryAugmenter)
                .build();

        return builder
                .defaultSystem(systemPrompt)
                .defaultAdvisors(advisors -> advisors
                        .param(LlmCall.PARAM, LlmCall.ANSWER_FILE_QUESTION)
                        .advisors(
                                MessageChatMemoryAdvisor.builder(chatMemory).build(),
                                ragAdvisor
                        ))
                .build();
    }

    @Bean
    public CompressionQueryTransformer fileQuestionSubject(ChatClient transformerChatClient) {
        ChatClient.Builder subjectFinder = transformerChatClient.mutate()
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.FIND_FILE_SUBJECT));

        return CompressionQueryTransformer.builder()
                .chatClientBuilder(subjectFinder)
                .promptTemplate(new PromptTemplate(subjectPrompt))
                .build();
    }

    @Bean
    public PromptTemplate missingFileTemplate() {
        return new PromptTemplate(missingFilePrompt);
    }

    @Bean
    public ChatClient biddingMentionChatClient(ChatClient.Builder builder, TokenLimitProperties tokenLimits) {
        return builder
                .defaultOptions(ChatOptions.builder()
                        .maxTokens(tokenLimits.biddingMention()))
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.FIND_MENTIONED_BIDDINGS))
                .build();
    }

    @Bean
    public PromptTemplate biddingMentionTemplate() {
        return new PromptTemplate(biddingMentionPrompt);
    }

    @Bean
    public PromptTemplate biddingChoiceTemplate() {
        return new PromptTemplate(biddingChoicePrompt);
    }

}
