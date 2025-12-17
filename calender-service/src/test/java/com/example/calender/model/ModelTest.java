package com.example.calender.model;

import com.fasterxml.jackson.databind.ObjectMapper;
import com.fasterxml.jackson.datatype.jsr310.JavaTimeModule;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;

import java.time.ZonedDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

public class ModelTest {

    private ObjectMapper objectMapper;

    @BeforeEach
    void setUp() {
        objectMapper = new ObjectMapper();
        objectMapper.registerModule(new JavaTimeModule());
    }

    @Test
    void testEvent() throws Exception {
        Event event = new Event();
        event.setId(1L);
        event.setTitle("Test Event");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));

        String json = objectMapper.writeValueAsString(event);
        Event deserializedEvent = objectMapper.readValue(json, Event.class);

        assertEquals(event.getId(), deserializedEvent.getId());
        assertEquals(event.getTitle(), deserializedEvent.getTitle());
    }

    @Test
    void testEventBase() throws Exception {
        EventBase eventBase = new EventBase();
        eventBase.setTitle("Test Event");
        eventBase.setStartTime(ZonedDateTime.now());
        eventBase.setEndTime(ZonedDateTime.now().plusHours(1));

        String json = objectMapper.writeValueAsString(eventBase);
        EventBase deserializedEventBase = objectMapper.readValue(json, EventBase.class);

        assertEquals(eventBase.getTitle(), deserializedEventBase.getTitle());
    }

    @Test
    void testEventTag() throws Exception {
        String json = "\"WORK\"";
        EventTag eventTag = objectMapper.readValue(json, EventTag.class);
        assertEquals(EventTag.WORK, eventTag);
    }

    @Test
    void testRecurrenceRule() throws Exception {
        String json = "\"DAILY\"";
        RecurrenceRule recurrenceRule = objectMapper.readValue(json, RecurrenceRule.class);
        assertEquals(RecurrenceRule.DAILY, recurrenceRule);
    }
}
