package com.campusbites.ui;

import java.time.*;
import java.time.format.DateTimeFormatter;
import java.util.Locale;

/**
 * Friendly dates for the UI. Stored timestamps ("2026-11-29 19:30:56") are UTC; pickup times
 * ("2026-12-01 10:30") are campus local time as the seller typed them.
 */
final class When {
    private static final DateTimeFormatter STORED = DateTimeFormatter.ofPattern("uuuu-MM-dd HH:mm[:ss]");
    private static final DateTimeFormatter CLOCK = DateTimeFormatter.ofPattern("h:mm a", Locale.ENGLISH);
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);
    private static final DateTimeFormatter MONTH = DateTimeFormatter.ofPattern("MMMM uuuu", Locale.ENGLISH);
    private When() {}

    /** A stored UTC timestamp in this computer's time zone, or null if it cannot be read. */
    static LocalDateTime local(String utc) {
        if (utc == null || utc.isBlank()) return null;
        try { return LocalDateTime.parse(utc.strip().replace('T', ' '), STORED).atOffset(ZoneOffset.UTC).atZoneSameInstant(ZoneId.systemDefault()).toLocalDateTime(); }
        catch (RuntimeException unreadable) { return null; }
    }

    /** "10:24 AM" today, "Nov 25" otherwise. For conversation lists. */
    static String shortStamp(String utc) {
        LocalDateTime t = local(utc); if (t == null) return utc == null ? "" : utc;
        return t.toLocalDate().equals(LocalDate.now()) ? t.format(CLOCK) : t.format(DAY);
    }

    /** "10:24 AM". */
    static String clock(String utc) { LocalDateTime t = local(utc); return t == null ? "" : t.format(CLOCK); }

    /** "Nov 27". */
    static String day(String utc) { LocalDateTime t = local(utc); return t == null ? "" : t.format(DAY); }

    /** "November 2026". */
    static String month(String utc) { LocalDateTime t = local(utc); return t == null ? "Earlier" : t.format(MONTH); }

    /** "Today" / "Yesterday" / "Nov 27" for a message day divider. */
    static String dayLabel(String utc) {
        LocalDateTime t = local(utc); if (t == null) return "";
        LocalDate d = t.toLocalDate(), today = LocalDate.now();
        return d.equals(today) ? "Today" : d.equals(today.minusDays(1)) ? "Yesterday" : t.format(DAY);
    }

    /** Pickup time as the seller set it: "Today, 10:30 AM", "Tomorrow, 12:00 PM", "Dec 3, 3:00 PM". */
    static String pickup(String value) {
        if (value == null || value.isBlank()) return null;
        try {
            LocalDateTime t = LocalDateTime.parse(value.strip(), STORED);
            LocalDate d = t.toLocalDate(), today = LocalDate.now();
            String day = d.equals(today) ? "Today" : d.equals(today.plusDays(1)) ? "Tomorrow" : d.equals(today.minusDays(1)) ? "Yesterday" : t.format(DAY);
            return day + ", " + t.format(CLOCK);
        } catch (RuntimeException unreadable) { return value; }
    }

    /** Just the clock part of a pickup time: "10:30 AM". */
    static String pickupClock(String value) {
        if (value == null || value.isBlank()) return null;
        try { return LocalDateTime.parse(value.strip(), STORED).format(CLOCK); } catch (RuntimeException unreadable) { return value; }
    }
}
