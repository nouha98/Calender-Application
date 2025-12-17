package com.example.calenderservice.Mapper;

import com.example.calender.model.Event;
import com.example.calenderservice.Dto.EventDto;
import com.example.calenderservice.entity.RecurrenceRule;
import org.junit.jupiter.api.Test;
import org.mapstruct.factory.Mappers;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;

public class EventMapperTest {

    private final EventMapper eventMapper = Mappers.getMapper(EventMapper.class);

    @Test
    void shouldMapToGenerated() {
        EventDto eventDto = EventDto.builder()
                .title("Test Event")
                .recurrence(RecurrenceRule.DAILY)
                .build();

        Event generatedEvent = eventMapper.toGenerated(eventDto);

        assertNotNull(generatedEvent);
        assertEquals("Test Event", generatedEvent.getTitle());
        assertEquals(com.example.calender.model.RecurrenceRule.DAILY, generatedEvent.getRecurrence());
    }

    @Test
    void shouldMapFromGenerated() {
        Event generatedEvent = new Event();
        generatedEvent.setTitle("Generated Event");
        generatedEvent.setRecurrence(com.example.calender.model.RecurrenceRule.WEEKLY);

        EventDto eventDto = eventMapper.fromGenerated(generatedEvent);

        assertNotNull(eventDto);
        assertEquals("Generated Event", eventDto.title());
        assertEquals(RecurrenceRule.WEEKLY, eventDto.recurrence());
    }
} 