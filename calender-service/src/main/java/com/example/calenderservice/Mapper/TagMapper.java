package com.example.calenderservice.Mapper;

import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.entity.Tag;
import org.mapstruct.Mapper;

@Mapper(componentModel = "spring")
public interface TagMapper {
    TagDto toDto(Tag entity);
    Tag toEntity(TagDto dto);
}