package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.configs.ai.FileExcerptProperties;
import com.chatbot.bula.domains.bidding.BiddingService;
import com.chatbot.bula.domains.costsheet.CostSheetFile;
import com.chatbot.bula.domains.costsheet.CostSheetReader;
import com.chatbot.bula.domains.costsheet.CostSheetService;
import com.chatbot.bula.domains.uploadedfile.chunk.FileChunkIndex;
import com.chatbot.bula.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.bula.domains.uploadedfile.identification.FileIdentifier;
import com.chatbot.bula.domains.uploadedfile.identification.IdentifiedFile;
import com.chatbot.bula.domains.uploadedfile.identification.TermsMatcher;
import com.chatbot.bula.mappers.UploadedFileMapper;
import jakarta.persistence.EntityNotFoundException;
import lombok.RequiredArgsConstructor;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

@Service
@RequiredArgsConstructor
public class UploadedFileService {

    private final UploadedFileRepository uploadedFileRepository;
    private final UploadedFileMapper uploadedFileMapper;
    private final PdfReader pdfReader;
    private final FileIdentifier fileIdentifier;
    private final BiddingService biddingService;
    private final TermsMatcher termsMatcher;
    private final FileExcerptProperties fileExcerpt;
    private final FileChunkIndex fileChunkIndex;
    private final SignatureDate signatureDate;
    private final CostSheetReader costSheetReader;
    private final CostSheetService costSheetService;

    @Transactional
    public UploadedFileResponse upload(String name, byte[] content) {
        String contentHash = DigestUtils.sha256Hex(content);

        UploadedFileEntity uploadedFile = uploadedFileRepository.findByContentHash(contentHash)
                .orElseGet(() -> read(name, contentHash, content));

        if (uploadedFile.getType() == null) {
            identify(uploadedFile);
        }

        UploadedFileEntity savedFile = uploadedFileRepository.saveAndFlush(uploadedFile);

        if (!savedFile.isCostSheet()) {
            fileChunkIndex.addIfMissing(savedFile);
        }

        return uploadedFileMapper.toResponse(savedFile);
    }

    @Transactional
    public List<UploadedFileEntity> linkTermsInChat(UUID chatId) {
        List<UploadedFileEntity> files = uploadedFileRepository.findAllByChatId(chatId);
        List<UploadedFileEntity> notices = files.stream()
                .filter(UploadedFileEntity::isNoticeOfBidding)
                .toList();

        files.stream()
                .filter(UploadedFileEntity::isTermsWithoutBidding)
                .forEach(terms -> linkToNotice(terms, notices));

        return files.stream()
                .filter(UploadedFileEntity::isTermsWithoutBidding)
                .toList();
    }

    public boolean existsInChat(UUID chatId) {
        return uploadedFileRepository.existsByChatId(chatId);
    }

    @Transactional
    public List<BiddingFiles> biddingsInChat(UUID chatId) {
        List<UploadedFileEntity> documents = uploadedFileRepository.findAllByChatId(chatId)
                .stream()
                .filter(file -> !file.isCostSheet())
                .toList();
        List<UploadedFileEntity> files = currentVersions(documents);

        files.forEach(fileChunkIndex::addIfMissing);

        Map<String, List<UploadedFileEntity>> filesByBidding = files.stream()
                .sorted(Comparator.comparing(UploadedFileEntity::getUploadedAt))
                .collect(Collectors.groupingBy(UploadedFileEntity::biddingGroup, LinkedHashMap::new, Collectors.toList()));

        return filesByBidding.values()
                .stream()
                .map(BiddingFiles::of)
                .toList();
    }

    private List<UploadedFileEntity> currentVersions(List<UploadedFileEntity> files) {
        Map<String, UploadedFileEntity> newestByGroup = files.stream()
                .collect(Collectors.toMap(
                        UploadedFileEntity::versionGroup,
                        Function.identity(),
                        (file, other) -> file.isNewerThan(other) ? file : other,
                        LinkedHashMap::new
                ));

        return List.copyOf(newestByGroup.values());
    }

    private void linkToNotice(UploadedFileEntity terms, List<UploadedFileEntity> notices) {
        if (notices.isEmpty()) {
            return;
        }

        termsMatcher.noticeOf(terms, notices)
                .ifPresent(notice -> terms.setBidding(notice.getBidding()));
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
        String text = textOf(uploadedFile);

        return "Arquivo: " + uploadedFile.getName() + "\n" + text.substring(0, Math.min(text.length(), characters));
    }

    private String textOf(UploadedFileEntity uploadedFile) {
        if (uploadedFile.isCostSheet()) {
            return costSheetService.describe(uploadedFile);
        }

        return uploadedFile.getPages()
                .stream()
                .map(UploadedFilePageEntity::getContent)
                .collect(Collectors.joining("\n"));
    }

    private UploadedFileEntity read(String name, String contentHash, byte[] content) {
        if (costSheetReader.canRead(content)) {
            return readCostSheet(name, contentHash, content);
        }

        return readPdf(name, contentHash, content);
    }

    private UploadedFileEntity readCostSheet(String name, String contentHash, byte[] content) {
        CostSheetFile file = costSheetReader.read(content);
        UploadedFileEntity uploadedFile = uploadedFileMapper.toEntity(name, contentHash);
        uploadedFile.setType(UploadedFileType.COST_SHEET);
        biddingService.register(file.bidding(), false)
                .ifPresent(uploadedFile::setBidding);

        costSheetService.save(file.costSheet(), uploadedFileRepository.save(uploadedFile));

        return uploadedFile;
    }

    private UploadedFileEntity readPdf(String name, String contentHash, byte[] content) {
        PdfDocument document = pdfReader.read(content);
        UploadedFileEntity uploadedFile = uploadedFileMapper.toEntity(name, contentHash);
        List<String> texts = document.pages()
                .stream()
                .map(PdfPage::content)
                .toList();

        document.pages()
                .stream()
                .map(page -> uploadedFileMapper.toPageEntity(uploadedFile, page))
                .forEach(uploadedFile.getPages()::add);

        uploadedFile.setPdfCreatedAt(document.createdAt());
        uploadedFile.setPublishedOn(signatureDate.latestIn(texts).orElse(null));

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
