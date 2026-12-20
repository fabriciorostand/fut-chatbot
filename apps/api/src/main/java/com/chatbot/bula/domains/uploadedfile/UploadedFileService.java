package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.configs.ai.FileExcerptProperties;
import com.chatbot.bula.domains.bidding.BiddingService;
import com.chatbot.bula.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.bula.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.bula.domains.uploadedfile.identification.IdentifiedFile;
import com.chatbot.bula.mappers.UploadedFileMapper;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Set;
import java.util.UUID;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UploadedFileService {

    private final UploadedFileRepository uploadedFileRepository;
    private final UploadedFileMapper uploadedFileMapper;
    private final PdfReader pdfReader;
    private final FileIdentifier fileIdentifier;
    private final BiddingService biddingService;
    private final FileExcerptProperties fileExcerpt;

    @Transactional
    public UploadedFileResponse upload(String name, byte[] content) {
        String contentHash = DigestUtils.sha256Hex(content);

        UploadedFileEntity uploadedFile = uploadedFileRepository.findByContentHash(contentHash)
                .orElseGet(() -> read(name, contentHash, content));

        if (uploadedFile.getType() == null) {
            identify(uploadedFile);
        }

        return uploadedFileMapper.toResponse(uploadedFileRepository.save(uploadedFile));
    }

    public List<UploadedFileEntity> findAllById(Set<UUID> ids) {
        List<UploadedFileEntity> uploadedFiles = uploadedFileRepository.findAllById(ids);

        if (uploadedFiles.size() < ids.size()) {
            throw new EntityNotFoundException("Arquivo não encontrado");
        }

        return uploadedFiles;
    }

    @Transactional(readOnly = true)
    public String excerptOf(Set<UUID> ids) {
        List<UploadedFileEntity> uploadedFiles = findAllById(ids);
        int charactersPerFile = fileExcerpt.maxCharacters() / uploadedFiles.size();

        return uploadedFiles.stream()
                .map(uploadedFile -> beginningOf(uploadedFile, charactersPerFile))
                .collect(Collectors.joining("\n\n"));
    }

    private String beginningOf(UploadedFileEntity uploadedFile, int characters) {
        String text = uploadedFile.getPages()
                .stream()
                .map(UploadedFilePageEntity::getContent)
                .collect(Collectors.joining("\n"));

        return "Arquivo: " + uploadedFile.getName() + "\n" + text.substring(0, Math.min(text.length(), characters));
    }

    private UploadedFileEntity read(String name, String contentHash, byte[] content) {
        List<PdfPage> pages = pdfReader.read(content);
        UploadedFileEntity uploadedFile = uploadedFileMapper.toEntity(name, contentHash);

        pages.stream()
                .map(page -> uploadedFileMapper.toPageEntity(uploadedFile, page))
                .forEach(uploadedFile.getPages()::add);

        return uploadedFile;
    }

    private void identify(UploadedFileEntity uploadedFile) {
        List<String> pages = uploadedFile.getPages()
                .stream()
                .map(UploadedFilePageEntity::getContent)
                .toList();

        fileIdentifier.identify(pages)
                .ifPresent(identified -> classify(uploadedFile, identified));
    }

    private void classify(UploadedFileEntity uploadedFile, IdentifiedFile identified) {
        uploadedFile.setType(identified.type());
        uploadedFile.setTermsStartPage(identified.termsStartPage());

        biddingService.register(identified.bidding(), identified.type().hasNotice())
                .ifPresent(uploadedFile::setBidding);
    }

}
