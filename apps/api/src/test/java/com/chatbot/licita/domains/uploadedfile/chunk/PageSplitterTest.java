package com.chatbot.licita.domains.uploadedfile.chunk;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class PageSplitterTest {

    private final PageSplitter pageSplitter = new PageSplitter();

    @Test
    void keepsShortPageInOneChunk() {
        assertThat(pageSplitter.split("1. DO OBJETO\n\n1.1. Suporte técnico"))
                .containsExactly("1. DO OBJETO\n1.1. Suporte técnico");
    }

    @Test
    void splitsPageBetweenLines() {
        String first = "a".repeat(300);
        String second = "b".repeat(300);

        assertThat(pageSplitter.split(first + "\n" + second)).containsExactly(first, second);
    }

    @Test
    void splitsLineLongerThanTheLimit() {
        List<String> chunks = pageSplitter.split("a".repeat(1200));

        assertThat(chunks).extracting(String::length).containsExactly(500, 500, 200);
    }

    @Test
    void hasNoChunksForEmptyPage() {
        assertThat(pageSplitter.split("")).isEmpty();
        assertThat(pageSplitter.split(" \n ")).isEmpty();
    }

}
