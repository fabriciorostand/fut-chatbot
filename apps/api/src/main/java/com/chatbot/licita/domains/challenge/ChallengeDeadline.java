package com.chatbot.licita.domains.challenge;

import com.chatbot.licita.domains.uploadedfile.chunk.PageReference;

import java.time.LocalDate;

public record ChallengeDeadline(LocalDate limit, PageReference reference, String notice) {
}
