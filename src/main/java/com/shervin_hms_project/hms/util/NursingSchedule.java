package com.shervin_hms_project.hms.util;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/** How often nursing tasks repeat, and which shift a time belongs to. */
public final class NursingSchedule {

    public static final String ONCE = "Once";
    public static final int SHIFT_HOURS = 8;
    /** In the order they come in a day. */
    public static final List<String> SHIFTS = List.of("AM", "PM", "NT");

    private static final Pattern EVERY_HOURS = Pattern.compile("every (\\d{1,2}) hours", Pattern.CASE_INSENSITIVE);
    private static final Map<String, Integer> NAMED = Map.of(
            "every hour", 1, "every shift", 8, "daily", 24, "once daily", 24);

    private NursingSchedule() {
    }

    /** False for text the system cannot turn into times, such as "Continuous". */
    public static boolean isKnown(String frequency) {
        return ONCE.equalsIgnoreCase(frequency) || repeatHours(frequency) != null;
    }

    /** Hours between two times, or null when it does not repeat. */
    public static Integer repeatHours(String frequency) {
        Matcher every = EVERY_HOURS.matcher(frequency);
        if (every.matches()) {
            int hours = Integer.parseInt(every.group(1));
            return hours == 0 ? null : hours;
        }
        return NAMED.get(frequency.toLowerCase());
    }

    /** The first time after now, keeping the same clock times. A time that is still to come stays as it is. */
    public static LocalDateTime nextAfter(LocalDateTime due, int repeatHours, LocalDateTime now) {
        LocalDateTime next = due;
        while (!next.isAfter(now)) {
            next = next.plusHours(repeatHours);
        }
        return next;
    }

    /** Morning is 6 AM to 2 PM, afternoon 2 PM to 10 PM and night 10 PM to 6 AM. */
    public static String shiftAt(LocalDateTime time) {
        int hour = time.getHour();
        if (hour >= 6 && hour < 14) {
            return "AM";
        }
        return hour >= 14 && hour < 22 ? "PM" : "NT";
    }

    /** The day the shift at this time belongs to: the day it started. */
    public static LocalDate shiftDay(LocalDateTime time) {
        return time.getHour() < 6 ? time.toLocalDate().minusDays(1) : time.toLocalDate();
    }

    /** The time after the last minute of the shift that is on at this time. */
    public static LocalDateTime shiftEnd(LocalDateTime time) {
        return shiftEnd(shiftDay(time), shiftAt(time));
    }

    public static LocalDateTime shiftEnd(LocalDate day, String shift) {
        return shiftStart(day, shift).plusHours(SHIFT_HOURS);
    }

    /** The night shift starts on the given day and ends on the next. */
    public static LocalDateTime shiftStart(LocalDate day, String shift) {
        return day.atTime(shift.equals("AM") ? 6 : shift.equals("PM") ? 14 : 22, 0);
    }

    /** MON to SUN. */
    public static String dayName(LocalDate day) {
        return day.getDayOfWeek().name().substring(0, 3);
    }

    /** The name of a shift inside a sentence. */
    public static String shiftName(String shift) {
        return shift.equals("AM") ? "morning" : shift.equals("PM") ? "afternoon" : "night";
    }

    /** An assignment without one of the three shifts covers the whole day. */
    public static boolean covers(String assignedShift, String shift) {
        return assignedShift == null || !(assignedShift.equals("AM") || assignedShift.equals("PM") || assignedShift.equals("NT"))
                || assignedShift.equals(shift);
    }
}
