package com.example.calenderservice.Mapper;

import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.Dto.TagDto;
import com.example.calenderservice.entity.Event;
import com.example.calenderservice.entity.Tag;
import com.example.calenderservice.entity.RecurrenceRule;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;

import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.*;

@SpringBootTest
class MapperTest {

    @Autowired
    private EventMapper eventMapper;

    @Autowired
    private TagMapper tagMapper;

    @Test
    void eventMapper_ShouldMapEventToDto() {
        // Given
        Event event = new Event();
        event.setId(1L);
        event.setTitle("Test Event");
        event.setDescription("Test Description");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(RecurrenceRule.NONE);
        event.setLocation("Test Location");
        event.setCreatedBy("testuser");

        Tag tag = new Tag();
        tag.setId(1L);
        tag.setName("Work");
        tag.setColor("#ff0000");
        event.setTag(tag);

        // When
        EventDto dto = eventMapper.toDto(event);

        // Then
        assertNotNull(dto);
        assertEquals(event.getId(), dto.id());
        assertEquals(event.getTitle(), dto.title());
        assertEquals(event.getDescription(), dto.description());
        assertEquals(event.getStartTime(), dto.startTime());
        assertEquals(event.getEndTime(), dto.endTime());
        assertEquals(event.getRecurrence(), dto.recurrence());
        assertEquals(event.getLocation(), dto.location());
        assertEquals(event.getCreatedBy(), dto.createdBy());
        assertEquals(tag.getId(), dto.tag().id());
        assertEquals(tag.getName(), dto.tag().name());
        assertEquals(tag.getColor(), dto.tag().color());
    }

    @Test
    void eventMapper_ShouldMapDtoToEvent() {
        // Given
        ZonedDateTime now = ZonedDateTime.now();
        TagDto tagDto = new TagDto(1L, "Work", "#ff0000");
        EventDto eventDto = new EventDto(
            1L, "Title", "Description", now, now.plusHours(1), 
            tagDto, RecurrenceRule.NONE, 
            null, null, null, "location", "user",
            "user", false, null  // Added new fields: ownerUsername, isFromSharedCalendar, sharedCalendarColor
        );

        // When
        Event event = eventMapper.toEntity(eventDto);

        // Then
        assertNotNull(event);
        assertEquals(eventDto.id(), event.getId());
        assertEquals(eventDto.title(), event.getTitle());
        assertEquals(eventDto.description(), event.getDescription());
        assertEquals(eventDto.startTime(), event.getStartTime());
        assertEquals(eventDto.endTime(), event.getEndTime());
        assertEquals(eventDto.recurrence(), event.getRecurrence());
        assertEquals(eventDto.location(), event.getLocation());
        assertEquals(eventDto.createdBy(), event.getCreatedBy());
    }

    @Test
    void tagMapper_ShouldMapTagToDto() {
        // Given
        Tag tag = new Tag();
        tag.setId(1L);
        tag.setName("Personal");
        tag.setColor("#00ff00");

        // When
        TagDto dto = tagMapper.toDto(tag);

        // Then
        assertNotNull(dto);
        assertEquals(tag.getId(), dto.id());
        assertEquals(tag.getName(), dto.name());
        assertEquals(tag.getColor(), dto.color());
    }

    @Test
    void tagMapper_ShouldMapDtoToTag() {
        // Given
        TagDto tagDto = new TagDto(1L, "Work", "#ff0000");

        // When
        Tag tag = tagMapper.toEntity(tagDto);

        // Then
        assertNotNull(tag);
        assertEquals(tagDto.id(), tag.getId());
        assertEquals(tagDto.name(), tag.getName());
        assertEquals(tagDto.color(), tag.getColor());
    }
}