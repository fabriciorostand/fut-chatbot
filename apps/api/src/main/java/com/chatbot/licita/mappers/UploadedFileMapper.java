package com.chatbot.licita.mappers;

import com.chatbot.licita.domains.uploadedfile.PdfPage;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
import com.chatbot.licita.domains.uploadedfile.UploadedFilePageEntity;
import com.chatbot.licita.domains.uploadedfile.dtos.UploadedFileResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.Named;

import java.util.List;

@Mapper(componentModel = "spring", uses = BiddingMapper.class)
public interface UploadedFileMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uploadedAt", ignore = true)
    @Mapping(target = "pages", ignore = true)
    @Mapping(target = "type", ignore = true)
    @Mapping(target = "termsStartPage", ignore = true)
    @Mapping(target = "bidding", ignore = true)
    @Mapping(target = "publishedOn", ignore = true)
    @Mapping(target = "pdfCreatedAt", ignore = true)
    UploadedFileEntity toEntity(String name, String contentHash);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "uploadedFile", source = "uploadedFile")
    @Mapping(target = "pageNumber", source = "page.number")
    @Mapping(target = "content", source = "page.content")
    UploadedFilePageEntity toPageEntity(UploadedFileEntity uploadedFile, PdfPage page);

    @Mapping(target = "pageCount", expression = "java(entity.getPages().size())")
    @Mapping(target = "emptyPages", source = "pages", qualifiedByName = "emptyPages")
    UploadedFileResponse toResponse(UploadedFileEntity entity);

    @Named("emptyPages")
    default List<Integer> emptyPages(List<UploadedFilePageEntity> pages) {
        return pages.stream()
                .filter(page -> page.getContent().isBlank())
                .map(UploadedFilePageEntity::getPageNumber)
                .toList();
    }

}
