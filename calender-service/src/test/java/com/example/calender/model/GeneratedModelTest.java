
package com.example.calender.model;

import org.junit.jupiter.api.Test;
import java.time.ZonedDateTime;
import static org.junit.jupiter.api.Assertions.*;

public class GeneratedModelTest {

    @Test
    void testEvent() {
        Event event1 = new Event();
        event1.setId(1L);
        event1.setTitle("Test Event");
        event1.setDescription("Description");
        event1.setLocation("Location");
        event1.setStartTime(ZonedDateTime.now());
        event1.setEndTime(ZonedDateTime.now().plusHours(1));
        event1.setEventTag(EventTag.WORK);
        event1.setRecurrence(RecurrenceRule.DAILY);
        event1.setRecurrenceEnd(ZonedDateTime.now().plusDays(1));

        Event event2 = new Event();
        event2.setId(1L);
        event2.setTitle("Test Event");
        event2.setDescription("Description");
        event2.setLocation("Location");
        event2.setStartTime(event1.getStartTime());
        event2.setEndTime(event1.getEndTime());
        event2.setEventTag(EventTag.WORK);
        event2.setRecurrence(RecurrenceRule.DAILY);
        event2.setRecurrenceEnd(event1.getRecurrenceEnd());

        assertEquals(event1, event2);
        assertEquals(event1.hashCode(), event2.hashCode());
        assertNotNull(event1.toString());
    }

    @Test
    void testEventBase() {
        EventBase eventBase1 = new EventBase();
        eventBase1.setTitle("Test Event");
        eventBase1.setDescription("Description");
        eventBase1.setLocation("Location");
        eventBase1.setStartTime(ZonedDateTime.now());
        eventBase1.setEndTime(ZonedDateTime.now().plusHours(1));
        eventBase1.setEventTag(EventTag.WORK);
        eventBase1.setRecurrence(RecurrenceRule.DAILY);
        eventBase1.setRecurrenceEnd(ZonedDateTime.now().plusDays(1));

        EventBase eventBase2 = new EventBase();
        eventBase2.setTitle("Test Event");
        eventBase2.setDescription("Description");
        eventBase2.setLocation("Location");
        eventBase2.setStartTime(eventBase1.getStartTime());
        eventBase2.setEndTime(eventBase1.getEndTime());
        eventBase2.setEventTag(EventTag.WORK);
        eventBase2.setRecurrence(RecurrenceRule.DAILY);
        eventBase2.setRecurrenceEnd(eventBase1.getRecurrenceEnd());

        assertEquals(eventBase1, eventBase2);
        assertEquals(eventBase1.hashCode(), eventBase2.hashCode());
        assertNotNull(eventBase1.toString());
    }
}
