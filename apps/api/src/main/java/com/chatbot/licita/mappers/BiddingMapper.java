package com.chatbot.licita.mappers;

import com.chatbot.licita.domains.bidding.BiddingDetails;
import com.chatbot.licita.domains.bidding.BiddingEntity;
import com.chatbot.licita.domains.bidding.dtos.BiddingResponse;
import org.mapstruct.BeanMapping;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;
import org.mapstruct.MappingTarget;
import org.mapstruct.NullValuePropertyMappingStrategy;

@Mapper(componentModel = "spring")
public interface BiddingMapper {

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @Mapping(target = "pncpNumber", ignore = true)
    BiddingEntity toEntity(BiddingDetails details);

    @Mapping(target = "id", ignore = true)
    @Mapping(target = "createdAt", ignore = true)
    @BeanMapping(nullValuePropertyMappingStrategy = NullValuePropertyMappingStrategy.IGNORE)
    void copyFilledFields(BiddingEntity source, @MappingTarget BiddingEntity target);

    BiddingResponse toResponse(BiddingEntity entity);

}
