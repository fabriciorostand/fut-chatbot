package com.chatbot.licita.domains.clause;

import com.chatbot.licita.domains.clause.ReadClauses.ReadClause;
import com.chatbot.licita.domains.clause.ReadEvaluations.ReadEvaluation;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileRepository;
import com.chatbot.licita.rag.DocumentCatalog;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class ClauseService {

    private final UploadedFileRepository uploadedFileRepository;
    private final ClauseRepository clauseRepository;
    private final ClauseReader clauseReader;
    private final ClauseEvaluator clauseEvaluator;
    private final DocumentCatalog documentCatalog;

    @Transactional
    public List<ClauseEntity> clausesOf(BiddingFiles bidding) {
        readFilesOf(bidding);

        return clauseRepository.findAllByUploadedFileIdInOrderByPosition(bidding.fileIds());
    }

    @Transactional
    public List<String> governingLawsOf(BiddingFiles bidding) {
        List<String> laws = readFilesOf(bidding).stream()
                .map(UploadedFileEntity::getGoverningLaw)
                .filter(Objects::nonNull)
                .distinct()
                .toList();

        return documentCatalog.named(laws);
    }

    private List<UploadedFileEntity> readFilesOf(BiddingFiles bidding) {
        List<UploadedFileEntity> files = uploadedFileRepository.findAllById(bidding.fileIds());

        if (!files.stream().allMatch(UploadedFileEntity::hasReadClauses)) {
            replace(files, clauseReader.read(files));
        }

        return files;
    }

    private void replace(List<UploadedFileEntity> files, ReadClauses read) {
        Map<String, UploadedFileEntity> filesByLabel = files.stream()
                .collect(Collectors.toMap(UploadedFileEntity::label, Function.identity()));
        List<ClauseEntity> clauses = IntStream.range(0, read.clauses().size())
                .mapToObj(position -> toEntity(read.clauses().get(position), position, filesByLabel))
                .toList();
        List<UUID> fileIds = files.stream()
                .map(UploadedFileEntity::getId)
                .toList();
        Instant readAt = Instant.now();

        evaluate(clauses, documentCatalog.named(read.governingLaws()));
        clauseRepository.deleteAllByUploadedFileIdIn(fileIds);
        files.forEach(file -> {
            file.setClausesReadAt(readAt);
            file.setGoverningLaw(read.governingLaw());
        });
        clauseRepository.saveAll(clauses);
    }

    private void evaluate(List<ClauseEntity> clauses, List<String> laws) {
        Map<Integer, ReadEvaluation> evaluationsByNumber = clauseEvaluator.evaluate(clauses, laws)
                .evaluations()
                .stream()
                .collect(Collectors.toMap(ReadEvaluation::number, Function.identity(), (first, second) -> first));

        IntStream.range(0, clauses.size())
                .forEach(index -> apply(clauses.get(index), evaluationOf(index + 1, evaluationsByNumber)));
    }

    private ReadEvaluation evaluationOf(int number, Map<Integer, ReadEvaluation> evaluationsByNumber) {
        ReadEvaluation evaluation = evaluationsByNumber.get(number);

        if (evaluation == null) {
            throw new IllegalStateException("Clause " + number + " was not evaluated");
        }

        return evaluation;
    }

    private void apply(ClauseEntity clause, ReadEvaluation evaluation) {
        clause.setRiskLevel(evaluation.riskLevel());
        clause.setRiskReason(evaluation.reason());
        clause.setLegalBasis(evaluation.legalBasis());
    }

    private ClauseEntity toEntity(ReadClause read, int position, Map<String, UploadedFileEntity> filesByLabel) {
        ClauseEntity clause = new ClauseEntity();
        clause.setUploadedFile(fileOf(read, filesByLabel));
        clause.setTopic(read.topic());
        clause.setDescription(read.description());
        clause.setPage(read.page());
        clause.setPosition(position);

        return clause;
    }

    private UploadedFileEntity fileOf(ReadClause read, Map<String, UploadedFileEntity> filesByLabel) {
        UploadedFileEntity file = filesByLabel.get(read.file());

        if (file == null) {
            throw new IllegalStateException("Clause read from unknown file " + read.file() + ": " + read.description());
        }

        return file;
    }

}
