package com.example.calenderservice.Mapper;

import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.entity.Event;
import org.mapstruct.Mapper;
import org.mapstruct.Mapping;

@Mapper(componentModel = "spring", uses = {com.example.calenderservice.Mapper.TagMapper.class})
public interface EventMapper {

    EventDto toDto(Event event);

    @Mapping(target = "createdBy", source = "createdBy")
    @Mapping(target = "collaborators", ignore = true)
    Event toEntity(EventDto eventDto);

    com.example.calender.model.Event toGenerated(EventDto eventDto);

    EventDto fromGenerated(com.example.calender.model.Event event);

}
