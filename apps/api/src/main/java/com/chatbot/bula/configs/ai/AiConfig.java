package com.chatbot.bula.configs.ai;

import com.chatbot.bula.configs.langfuse.LlmCall;
import com.chatbot.bula.rag.MultiQueryRetriever;
import com.chatbot.bula.rag.OriginalQuestion;
import com.chatbot.bula.rag.RetrievalOrderJoiner;
import com.chatbot.bula.rag.SourceFormatter;
import org.springframework.ai.chat.client.ChatClient;
import org.springframework.ai.chat.client.advisor.MessageChatMemoryAdvisor;
import org.springframework.ai.chat.memory.ChatMemory;
import org.springframework.ai.chat.memory.MessageWindowChatMemory;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.prompt.ChatOptions;
import org.springframework.ai.chat.prompt.PromptTemplate;
import org.springframework.ai.rag.advisor.RetrievalAugmentationAdvisor;
import org.springframework.ai.rag.generation.augmentation.ContextualQueryAugmenter;
import org.springframework.ai.rag.preretrieval.query.transformation.CompressionQueryTransformer;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.core.io.Resource;

@Configuration
@EnableConfigurationProperties({RetrievalProperties.class, TokenLimitProperties.class, FileExcerptProperties.class})
public class AiConfig {

    @Value("classpath:ai/prompts/system-prompt.st")
    private Resource systemPrompt;

    @Value("classpath:ai/prompts/title-prompt.st")
    private Resource titlePrompt;

    @Value("classpath:ai/prompts/query-rewriter.st")
    private Resource queryRewriterPrompt;

    @Value("${rag.query-expansion-prompt}")
    private Resource queryExpansionPrompt;

    @Value("classpath:ai/prompts/reference-extraction.st")
    private Resource referenceExtractionPrompt;

    @Value("classpath:ai/prompts/rag-answer.st")
    private Resource ragAnswerPrompt;

    @Value("classpath:ai/prompts/file-answer.st")
    private Resource fileAnswerPrompt;

    @Value("classpath:ai/prompts/file-message.st")
    private Resource fileMessagePrompt;

    @Value("classpath:ai/prompts/missing-notice.st")
    private Resource missingNoticePrompt;

    @Value("classpath:ai/prompts/request-classification.st")
    private Resource requestClassificationPrompt;

    @Value("classpath:ai/prompts/unavailable-request.st")
    private Resource unavailableRequestPrompt;

    @Bean
    public ChatMemory chatMemory(JdbcChatMemoryRepository repository) {
        return MessageWindowChatMemory.builder()
                .chatMemoryRepository(repository)
                .maxMessages(15)
                .build();
    }

    @Bean
    public ChatClient chatClient(ChatClient.Builder builder,
                                 ChatMemory chatMemory,
                                 OriginalQuestion originalQuestion,
                                 CompressionQueryTransformer compressionQueryTransformer,
                                 MultiQueryRetriever multiQueryRetriever,
                                 RetrievalOrderJoiner retrievalOrderJoiner,
                                 SourceFormatter sourceFormatter) {
        ContextualQueryAugmenter queryAugmenter = ContextualQueryAugmenter.builder()
                .allowEmptyContext(true)
                .documentFormatter(sourceFormatter)
                .promptTemplate(new PromptTemplate(ragAnswerPrompt))
                .build();

        RetrievalAugmentationAdvisor ragAdvisor = RetrievalAugmentationAdvisor.builder()
                .queryTransformers(originalQuestion, compressionQueryTransformer)
                .documentRetriever(multiQueryRetriever)
                .documentJoiner(retrievalOrderJoiner)
                .queryAugmenter(queryAugmenter)
                .build();

        return builder
                .defaultSystem(systemPrompt)
                .defaultAdvisors(advisors -> advisors
                        .param(LlmCall.PARAM, LlmCall.ANSWER_QUESTION)
                        .advisors(
                                MessageChatMemoryAdvisor.builder(chatMemory).build(),
                                ragAdvisor
                        ))
                .build();
    }

    @Bean
    public ChatClient fileChatClient(ChatClient.Builder builder, ChatMemory chatMemory) {
        return builder
                .defaultSystem(fileAnswerPrompt)
                .defaultUser(fileMessagePrompt)
                .defaultAdvisors(advisors -> advisors
                        .param(LlmCall.PARAM, LlmCall.ANSWER_FILES)
                        .advisors(MessageChatMemoryAdvisor.builder(chatMemory).build()))
                .build();
    }

    @Bean
    public PromptTemplate missingNoticeTemplate() {
        return new PromptTemplate(missingNoticePrompt);
    }

    @Bean
    public ChatClient classificationChatClient(ChatClient.Builder builder, TokenLimitProperties tokenLimits) {
        return builder
                .defaultOptions(ChatOptions.builder()
                        .maxTokens(tokenLimits.requestClassification()))
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.CLASSIFY_REQUEST))
                .build();
    }

    @Bean
    public PromptTemplate requestClassificationTemplate() {
        return new PromptTemplate(requestClassificationPrompt);
    }

    @Bean
    public PromptTemplate unavailableRequestTemplate() {
        return new PromptTemplate(unavailableRequestPrompt);
    }

    @Bean
    public ChatClient titleChatClient(ChatClient.Builder builder) {
        return builder
                .defaultSystem(titlePrompt)
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.GENERATE_TITLE))
                .build();
    }

    @Bean
    public ChatClient transformerChatClient(ChatClient.Builder builder, TokenLimitProperties tokenLimits) {
        return builder
                .defaultOptions(ChatOptions.builder()
                        .maxTokens(tokenLimits.queryTransformation()))
                .build();
    }

    @Bean
    public CompressionQueryTransformer compressionQueryTransformer(ChatClient transformerChatClient) {
        ChatClient.Builder rewriter = transformerChatClient.mutate()
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.REWRITE_QUESTION));

        return CompressionQueryTransformer.builder()
                .chatClientBuilder(rewriter)
                .promptTemplate(new PromptTemplate(queryRewriterPrompt))
                .build();
    }

    @Bean
    public PromptTemplate queryExpansionTemplate() {
        return new PromptTemplate(queryExpansionPrompt);
    }

    @Bean
    public ChatClient referenceChatClient(ChatClient transformerChatClient, TokenLimitProperties tokenLimits) {
        return transformerChatClient.mutate()
                .defaultOptions(ChatOptions.builder()
                        .maxTokens(tokenLimits.referenceExtraction()))
                .defaultAdvisors(advisors -> advisors.param(LlmCall.PARAM, LlmCall.EXTRACT_REFERENCES))
                .build();
    }

    @Bean
    public PromptTemplate referenceExtractionTemplate() {
        return new PromptTemplate(referenceExtractionPrompt);
    }

}
