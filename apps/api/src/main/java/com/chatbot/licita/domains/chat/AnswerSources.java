package com.chatbot.licita.domains.chat;

import com.chatbot.licita.domains.uploadedfile.chunk.PageCitations;
import com.chatbot.licita.rag.LegalReferences;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.stream.Stream;

@Component
@RequiredArgsConstructor
public class AnswerSources {

    private static final String COMPANY_PROFILE = "Perfil da empresa";

    private final LegalReferences legalReferences;
    private final PageCitations pageCitations;

    public List<String> of(ChatRequestContext chatRequest) {
        List<String> norms = legalReferences.citations(chatRequest.getDocuments());
        List<String> pages = pageCitations.sourcesOf(chatRequest.getAnswer().toString(), chatRequest.getFilePages());
        Stream<String> profile = chatRequest.isUsedCompanyProfile() ? Stream.of(COMPANY_PROFILE) : Stream.empty();

        Stream<String> collectiveAgreement = Stream.ofNullable(chatRequest.getCollectiveAgreement())
                .filter(name -> chatRequest.getAnswer().indexOf(name) >= 0)
                .map(name -> "Convenção coletiva " + name);

        Stream<String> pncp = chatRequest.getPncpNumbers()
                .stream()
                .map(number -> "PNCP " + number);

        return Stream.of(norms.stream(), pages.stream(), chatRequest.getCostSheets().stream(), collectiveAgreement, pncp, profile)
                .flatMap(sources -> sources)
                .distinct()
                .toList();
    }

}
