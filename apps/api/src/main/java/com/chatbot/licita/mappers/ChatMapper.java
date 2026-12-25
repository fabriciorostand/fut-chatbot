package com.chatbot.licita.mappers;

import com.chatbot.licita.domains.chat.ChatEntity;
import com.chatbot.licita.domains.chat.dtos.ChatRequest;
import com.chatbot.licita.domains.chat.dtos.ChatResponse;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring")
public interface ChatMapper {

    ChatEntity toEntity(ChatRequest request);

    @Mapping(target = "chatId", source = "id")
    ChatResponse toResponse(ChatEntity entity);

}
