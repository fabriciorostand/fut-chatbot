package com.chatbot.bula.mappers;

import com.chatbot.bula.domains.chat.ChatEntity;
import com.chatbot.bula.domains.message.MessageEntity;
import com.chatbot.bula.domains.message.MessageSender;
import com.chatbot.bula.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.bula.domains.uploadedfile.UploadedFileEntity;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

import java.util.List;

@Mapper(componentModel = "spring")
public interface MessageMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "sentAt", expression = "java(java.time.Instant.now())")
    MessageEntity toEntity(ChatEntity chat, MessageSender sender, String content, List<UploadedFileEntity> files);

    MessageHistoryResponse toResponse(MessageEntity entity);

}
