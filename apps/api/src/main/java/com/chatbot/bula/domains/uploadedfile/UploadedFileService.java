package com.chatbot.bula.domains.uploadedfile;

import com.chatbot.bula.domains.uploadedfile.dtos.UploadedFileResponse;
import com.chatbot.bula.mappers.UploadedFileMapper;
import lombok.RequiredArgsConstructor;
import org.apache.commons.codec.digest.DigestUtils;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;

@Service
@RequiredArgsConstructor
public class UploadedFileService {

    private final UploadedFileRepository uploadedFileRepository;
    private final UploadedFileMapper uploadedFileMapper;
    private final PdfReader pdfReader;

    @Transactional
    public UploadedFileResponse upload(String name, byte[] content) {
        String contentHash = DigestUtils.sha256Hex(content);

        UploadedFileEntity uploadedFile = uploadedFileRepository.findByContentHash(contentHash)
                .orElseGet(() -> save(name, contentHash, content));

        return uploadedFileMapper.toResponse(uploadedFile);
    }

    private UploadedFileEntity save(String name, String contentHash, byte[] content) {
        List<PdfPage> pages = pdfReader.read(content);
        UploadedFileEntity uploadedFile = uploadedFileMapper.toEntity(name, contentHash);

        pages.stream()
                .map(page -> uploadedFileMapper.toPageEntity(uploadedFile, page))
                .forEach(uploadedFile.getPages()::add);

        return uploadedFileRepository.save(uploadedFile);
    }

}
