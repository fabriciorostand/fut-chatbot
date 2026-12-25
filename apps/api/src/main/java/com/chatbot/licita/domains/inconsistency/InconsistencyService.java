package com.chatbot.licita.domains.inconsistency;

import com.chatbot.licita.domains.inconsistency.ReadInconsistencies.ReadInconsistency;
import com.chatbot.licita.domains.uploadedfile.BiddingFiles;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class InconsistencyService {

    private final UploadedFileRepository uploadedFileRepository;
    private final InconsistencyRepository inconsistencyRepository;
    private final InconsistencyReader inconsistencyReader;

    @Transactional
    public List<InconsistencyEntity> inconsistenciesOf(BiddingFiles bidding) {
        List<UploadedFileEntity> files = uploadedFileRepository.findAllById(bidding.fileIds());

        if (!files.stream().allMatch(UploadedFileEntity::hasReadInconsistencies)) {
            replace(files, inconsistencyReader.read(files));
        }

        return inconsistencyRepository.findAllByUploadedFileIdInOrderByPosition(bidding.fileIds());
    }

    private void replace(List<UploadedFileEntity> files, ReadInconsistencies read) {
        Map<String, UploadedFileEntity> filesByLabel = files.stream()
                .collect(Collectors.toMap(UploadedFileEntity::label, Function.identity()));
        List<InconsistencyEntity> inconsistencies = IntStream.range(0, read.inconsistencies().size())
                .mapToObj(position -> toEntity(read.inconsistencies().get(position), position, filesByLabel))
                .toList();
        List<UUID> fileIds = files.stream()
                .map(UploadedFileEntity::getId)
                .toList();
        Instant readAt = Instant.now();

        inconsistencyRepository.deleteAllByUploadedFileIdIn(fileIds);
        files.forEach(file -> file.setInconsistenciesReadAt(readAt));
        inconsistencyRepository.saveAll(inconsistencies);
    }

    private InconsistencyEntity toEntity(ReadInconsistency read, int position, Map<String, UploadedFileEntity> filesByLabel) {
        InconsistencyEntity inconsistency = new InconsistencyEntity();
        inconsistency.setUploadedFile(fileOf(read.file(), read, filesByLabel));
        inconsistency.setPage(read.page());
        inconsistency.setExcerpt(read.excerpt());
        inconsistency.setDescription(read.description());
        inconsistency.setProposalEffect(read.proposalEffect());
        inconsistency.setPosition(position);

        if (read.otherFile() != null) {
            inconsistency.setOtherUploadedFile(fileOf(read.otherFile(), read, filesByLabel));
            inconsistency.setOtherPage(read.otherPage());
            inconsistency.setOtherExcerpt(read.otherExcerpt());
        }

        return inconsistency;
    }

    private UploadedFileEntity fileOf(String label, ReadInconsistency read, Map<String, UploadedFileEntity> filesByLabel) {
        UploadedFileEntity file = filesByLabel.get(label);

        if (file == null) {
            throw new IllegalStateException("Inconsistency read from unknown file " + label + ": " + read.description());
        }

        return file;
    }

}
