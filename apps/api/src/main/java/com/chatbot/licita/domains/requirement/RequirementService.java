package com.chatbot.licita.domains.requirement;

import com.chatbot.licita.domains.requirement.ReadRequirements.ReadRequirement;
import com.chatbot.licita.domains.requirement.ReadRequirements.ReadTeamRole;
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
public class RequirementService {

    private final UploadedFileRepository uploadedFileRepository;
    private final RequirementRepository requirementRepository;
    private final TeamRoleRepository teamRoleRepository;
    private final RequirementReader requirementReader;

    @Transactional
    public List<RequirementEntity> requirementsOf(BiddingFiles bidding) {
        readIfNeeded(bidding);

        return requirementRepository.findAllByUploadedFileIdInOrderByPosition(bidding.fileIds());
    }

    @Transactional
    public List<TeamRoleEntity> teamRolesOf(BiddingFiles bidding) {
        readIfNeeded(bidding);

        return teamRoleRepository.findAllByUploadedFileIdInOrderByPosition(bidding.fileIds());
    }

    private void readIfNeeded(BiddingFiles bidding) {
        List<UploadedFileEntity> files = uploadedFileRepository.findAllById(bidding.fileIds());

        if (files.stream().allMatch(UploadedFileEntity::hasReadRequirements)) {
            return;
        }

        replace(files, requirementReader.read(files));
    }

    private void replace(List<UploadedFileEntity> files, ReadRequirements read) {
        Map<String, UploadedFileEntity> filesByLabel = files.stream()
                .collect(Collectors.toMap(UploadedFileEntity::label, Function.identity()));
        List<RequirementEntity> requirements = IntStream.range(0, read.requirements().size())
                .mapToObj(position -> toRequirement(read.requirements().get(position), position, filesByLabel))
                .toList();
        List<TeamRoleEntity> teamRoles = IntStream.range(0, read.teamRoles().size())
                .mapToObj(position -> toTeamRole(read.teamRoles().get(position), position, filesByLabel))
                .toList();
        List<UUID> fileIds = files.stream()
                .map(UploadedFileEntity::getId)
                .toList();
        Instant readAt = Instant.now();

        requirementRepository.deleteAllByUploadedFileIdIn(fileIds);
        teamRoleRepository.deleteAllByUploadedFileIdIn(fileIds);
        files.forEach(file -> file.setRequirementsReadAt(readAt));
        requirementRepository.saveAll(requirements);
        teamRoleRepository.saveAll(teamRoles);
    }

    private RequirementEntity toRequirement(ReadRequirement read, int position, Map<String, UploadedFileEntity> filesByLabel) {
        RequirementEntity requirement = new RequirementEntity();
        requirement.setUploadedFile(fileOf(read.file(), read.description(), filesByLabel));
        requirement.setCategory(read.category());
        requirement.setDescription(read.description());
        requirement.setPage(read.page());
        requirement.setPosition(position);

        return requirement;
    }

    private TeamRoleEntity toTeamRole(ReadTeamRole read, int position, Map<String, UploadedFileEntity> filesByLabel) {
        TeamRoleEntity teamRole = new TeamRoleEntity();
        teamRole.setUploadedFile(fileOf(read.file(), read.role(), filesByLabel));
        teamRole.setRole(read.role());
        teamRole.setQuantity(read.quantity());
        teamRole.setQualifications(read.qualifications());
        teamRole.setProofMoment(read.proofMoment());
        teamRole.setPage(read.page());
        teamRole.setPosition(position);

        return teamRole;
    }

    private UploadedFileEntity fileOf(String label, String item, Map<String, UploadedFileEntity> filesByLabel) {
        UploadedFileEntity file = filesByLabel.get(label);

        if (file == null) {
            throw new IllegalStateException("Item read from unknown file " + label + ": " + item);
        }

        return file;
    }

}
