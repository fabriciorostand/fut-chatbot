package com.chatbot.bula.domains.message.classification;

import org.junit.jupiter.api.Test;

import java.util.Arrays;
import java.util.List;

import static com.chatbot.bula.domains.message.classification.RequestCategory.COSTS;
import static com.chatbot.bula.domains.message.classification.RequestCategory.DOCUMENT_QUESTION;
import static com.chatbot.bula.domains.message.classification.RequestCategory.LEGAL;
import static com.chatbot.bula.domains.message.classification.RequestCategory.OTHER;
import static com.chatbot.bula.domains.message.classification.RequestCategory.PAST_RESULTS;
import static com.chatbot.bula.domains.message.classification.RequestCategory.SIMILAR_BIDDINGS;
import static org.assertj.core.api.Assertions.assertThat;

class ClassifiedRequestsTest {

    @Test
    void usesKnowledgeBaseWhenNothingWasClassified() {
        assertThat(new ClassifiedRequests(null).usesKnowledgeBase()).isTrue();
        assertThat(requests().usesKnowledgeBase()).isTrue();
    }

    @Test
    void usesKnowledgeBaseForLegalQuestionInAnyPosition() {
        assertThat(requests(LEGAL).usesKnowledgeBase()).isTrue();
        assertThat(requests(COSTS, LEGAL).usesKnowledgeBase()).isTrue();
    }

    @Test
    void usesKnowledgeBaseForOtherSubjectsOnlyWhenAlone() {
        assertThat(requests(OTHER).usesKnowledgeBase()).isTrue();
        assertThat(requests(OTHER, COSTS).usesKnowledgeBase()).isFalse();
    }

    @Test
    void hasNoDefinedRequestWhenEmptyOrOnlyOtherSubjects() {
        assertThat(requests().hasNoDefinedRequest()).isTrue();
        assertThat(requests(OTHER).hasNoDefinedRequest()).isTrue();
        assertThat(requests(OTHER, COSTS).hasNoDefinedRequest()).isFalse();
        assertThat(requests(LEGAL).hasNoDefinedRequest()).isFalse();
    }

    @Test
    void listsEachUnavailableCategoryOnce() {
        assertThat(requests(PAST_RESULTS, LEGAL, PAST_RESULTS, SIMILAR_BIDDINGS).unavailable()).containsExactly(PAST_RESULTS, SIMILAR_BIDDINGS);
    }

    @Test
    void keepsTheWholeMessageWhenThereIsOnlyOneSubject() {
        ClassifiedRequests requests = new ClassifiedRequests(List.of(
                new ClassifiedRequest("e no edital?", DOCUMENT_QUESTION),
                new ClassifiedRequest("qual a página?", DOCUMENT_QUESTION)
        ));

        assertThat(requests.partAbout(DOCUMENT_QUESTION, "e no edital? qual a página?")).isEqualTo("e no edital? qual a página?");
    }

    @Test
    void separatesThePartOfEachSubject() {
        ClassifiedRequests requests = new ClassifiedRequests(List.of(
                new ClassifiedRequest("Qual o prazo na lei", LEGAL),
                new ClassifiedRequest("quanto devo cobrar?", COSTS),
                new ClassifiedRequest("e no edital?", DOCUMENT_QUESTION)
        ));

        assertThat(requests.partAbout(LEGAL, "Qual o prazo na lei, quanto devo cobrar? e no edital?")).isEqualTo("Qual o prazo na lei");
        assertThat(requests.partAbout(DOCUMENT_QUESTION, "Qual o prazo na lei, quanto devo cobrar? e no edital?")).isEqualTo("e no edital?");
    }

    private ClassifiedRequests requests(RequestCategory... categories) {
        return new ClassifiedRequests(Arrays.stream(categories)
                .map(category -> new ClassifiedRequest("", category))
                .toList());
    }

}
