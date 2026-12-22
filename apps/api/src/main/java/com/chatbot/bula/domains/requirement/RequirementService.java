package com.chatbot.bula.domains.requirement;

import com.chatbot.bula.domains.uploadedfile.BiddingFiles;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.bula.domains.uploadedfile.UploadedFileRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.IntStream;

@Service
@RequiredArgsConstructor
public class RequirementService {

    private final UploadedFileRepository uploadedFileRepository;
    private final RequirementRepository requirementRepository;
    private final RequirementReader requirementReader;

    @Transactional
    public List<RequirementEntity> requirementsOf(BiddingFiles bidding) {
        List<UploadedFileEntity> files = uploadedFileRepository.findAllById(bidding.fileIds());

        if (files.stream().allMatch(UploadedFileEntity::hasReadRequirements)) {
            return requirementRepository.findAllByUploadedFileIdInOrderByPosition(bidding.fileIds());
        }

        return replace(files, requirementReader.read(files));
    }

    private List<RequirementEntity> replace(List<UploadedFileEntity> files, ReadRequirements read) {
        Map<String, UploadedFileEntity> filesByLabel = files.stream()
                .collect(Collectors.toMap(UploadedFileEntity::label, Function.identity()));
        List<RequirementEntity> requirements = IntStream.range(0, read.requirements().size())
                .mapToObj(position -> toEntity(read.requirements().get(position), position, filesByLabel))
                .toList();
        Instant readAt = Instant.now();

        requirementRepository.deleteAllByUploadedFileIdIn(filesByLabel.values()
                .stream()
                .map(UploadedFileEntity::getId)
                .toList());
        files.forEach(file -> file.setRequirementsReadAt(readAt));

        return requirementRepository.saveAll(requirements);
    }

    private RequirementEntity toEntity(ReadRequirements.ReadRequirement read,
                                       int position,
                                       Map<String, UploadedFileEntity> filesByLabel) {
        RequirementEntity requirement = new RequirementEntity();
        requirement.setUploadedFile(fileOf(read, filesByLabel));
        requirement.setCategory(read.category());
        requirement.setDescription(read.description());
        requirement.setPage(read.page());
        requirement.setPosition(position);

        return requirement;
    }

    private UploadedFileEntity fileOf(ReadRequirements.ReadRequirement read, Map<String, UploadedFileEntity> filesByLabel) {
        UploadedFileEntity file = filesByLabel.get(read.file());

        if (file == null) {
            throw new IllegalStateException("Requirement read from unknown file " + read.file() + ": " + read.description());
        }

        return file;
    }

}
