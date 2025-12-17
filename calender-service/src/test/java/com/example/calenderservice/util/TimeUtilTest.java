package com.example.calenderservice.util;

import org.junit.jupiter.api.Test;
import java.time.ZoneId;
import java.time.ZoneOffset;
import java.time.ZonedDateTime;
import static org.junit.jupiter.api.Assertions.*;

public class TimeUtilTest {

    @Test
    public void testZoneOrUtc_ValidZone() {
        assertEquals(ZoneId.of("Europe/Berlin"), TimeUtil.zoneOrUtc("Europe/Berlin"));
    }

    @Test
    public void testZoneOrUtc_InvalidZone() {
        assertEquals(ZoneOffset.UTC, TimeUtil.zoneOrUtc("Invalid/Zone"));
    }

    @Test
    public void testToUtc() {
        ZonedDateTime local = ZonedDateTime.now(ZoneId.of("Europe/Berlin"));
        ZonedDateTime utc = TimeUtil.toUtc(local);
        assertEquals(ZoneOffset.UTC, utc.getZone());
    }

    @Test
    public void testToUser() {
        ZonedDateTime utc = ZonedDateTime.now(ZoneOffset.UTC);
        ZonedDateTime local = TimeUtil.toUser(utc, ZoneId.of("Europe/Berlin"));
        assertEquals(ZoneId.of("Europe/Berlin"), local.getZone());
    }
} 