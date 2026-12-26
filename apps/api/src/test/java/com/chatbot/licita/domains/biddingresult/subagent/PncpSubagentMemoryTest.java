package com.chatbot.licita.domains.biddingresult.subagent;

import com.chatbot.licita.evals.EvalDatabase;
import org.junit.jupiter.api.Test;
import org.springframework.ai.chat.memory.repository.jdbc.JdbcChatMemoryRepository;
import org.springframework.ai.chat.messages.UserMessage;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jdbc.test.autoconfigure.AutoConfigureTestDatabase;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.DynamicPropertyRegistry;
import org.springframework.test.context.DynamicPropertySource;
import org.testcontainers.junit.jupiter.Container;
import org.testcontainers.junit.jupiter.Testcontainers;
import org.testcontainers.postgresql.PostgreSQLContainer;

import java.util.List;
import java.util.UUID;

import static org.assertj.core.api.Assertions.assertThat;

@DataJpaTest
@Testcontainers
@AutoConfigureTestDatabase(replace = AutoConfigureTestDatabase.Replace.NONE)
class PncpSubagentMemoryTest {

    @Container
    private static final PostgreSQLContainer POSTGRES = new PostgreSQLContainer(EvalDatabase.PGVECTOR);

    @Autowired
    private JdbcTemplate jdbcTemplate;

    @DynamicPropertySource
    static void connection(DynamicPropertyRegistry registry) {
        registry.add("spring.datasource.url", POSTGRES::getJdbcUrl);
        registry.add("spring.datasource.username", POSTGRES::getUsername);
        registry.add("spring.datasource.password", POSTGRES::getPassword);
    }

    @Test
    void forgetsTheRequestsWhenTheChatIsDeleted() {
        JdbcChatMemoryRepository memory = JdbcChatMemoryRepository.builder()
                .jdbcTemplate(jdbcTemplate)
                .build();
        UUID deleted = UUID.randomUUID();
        UUID kept = UUID.randomUUID();
        List.of(deleted, kept).forEach(chat -> {
            jdbcTemplate.update("INSERT INTO chats (id, title) VALUES (?, 'Resultado')", chat);
            memory.saveAll(chat.toString(), List.of(new UserMessage("Quem venceu?")));
            memory.saveAll("pncp-" + chat, List.of(new UserMessage("Resultado do Pregão 7/2025")));
        });

        jdbcTemplate.update("DELETE FROM chats WHERE id = ?", deleted);

        assertThat(memory.findConversationIds()).containsExactlyInAnyOrder(kept.toString(), "pncp-" + kept);
    }

}
