package com.chatbot.bula.domains.challenge;

import com.chatbot.bula.domains.uploadedfile.chunk.PageReference;

import java.time.LocalDate;

public record ChallengeDeadline(LocalDate limit, PageReference reference, String notice) {
}
