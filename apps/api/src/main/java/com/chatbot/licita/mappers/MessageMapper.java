package com.chatbot.licita.mappers;

import com.chatbot.licita.domains.chat.ChatEntity;
import com.chatbot.licita.domains.message.MessageEntity;
import com.chatbot.licita.domains.message.MessageSender;
import com.chatbot.licita.domains.message.dtos.MessageHistoryResponse;
import com.chatbot.licita.domains.uploadedfile.UploadedFileEntity;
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
