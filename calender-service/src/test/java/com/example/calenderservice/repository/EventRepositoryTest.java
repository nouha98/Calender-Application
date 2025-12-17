package com.example.calenderservice.repository;

import com.example.calenderservice.entity.Event;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.autoconfigure.orm.jpa.DataJpaTest;
import java.time.ZonedDateTime;
import java.util.List;
import static org.junit.jupiter.api.Assertions.*;

@DataJpaTest
public class EventRepositoryTest {

    @Autowired
    private EventRepository eventRepository;

    @Test
    public void testFindEventsForUserInDateRange() {
        Event event = new Event();
        event.setCreatedBy("testuser");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        eventRepository.save(event);

        List<Event> events = eventRepository.findEventsForUserInDateRange(
                "testuser",
                ZonedDateTime.now().minusMinutes(1),
                ZonedDateTime.now().plusMinutes(1)
        );
        assertEquals(1, events.size());
    }

    @Test
    public void testFindForUserRecurringOrRange() {
        Event event = new Event();
        event.setCreatedBy("testuser");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE);
        eventRepository.save(event);

        List<Event> events = eventRepository.findForUserRecurringOrRange(
                "testuser",
                ZonedDateTime.now().minusMinutes(1),
                ZonedDateTime.now().plusMinutes(1)
        );
        assertEquals(1, events.size());
    }

    @Test
    public void testFindForUserOrCollaborator() {
        Event event = new Event();
        event.setCreatedBy("testuser");
        event.setStartTime(ZonedDateTime.now());
        event.setEndTime(ZonedDateTime.now().plusHours(1));
        event.setRecurrence(com.example.calenderservice.entity.RecurrenceRule.NONE);
        eventRepository.save(event);

        List<Event> events = eventRepository.findForUserOrCollaborator(
                "testuser",
                ZonedDateTime.now().minusMinutes(1),
                ZonedDateTime.now().plusHours(2)
        );
        assertEquals(1, events.size());
    }
} 