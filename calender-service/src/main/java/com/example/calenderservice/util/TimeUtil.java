package com.example.calenderservice.util;

import java.time.*;

public final class TimeUtil {
    private TimeUtil() {}

    public static ZoneId zoneOrUtc(String id) {
        try { return ZoneId.of(id); }        // “Europe/Berlin”, “America/NY”… 
        catch (Exception e) { return ZoneOffset.UTC; }
    }
    public static ZonedDateTime toUtc(ZonedDateTime local)     { return local.withZoneSameInstant(ZoneOffset.UTC); }
    public static ZonedDateTime toUser(ZonedDateTime utc, ZoneId zone) { return utc.withZoneSameInstant(zone); }
}
