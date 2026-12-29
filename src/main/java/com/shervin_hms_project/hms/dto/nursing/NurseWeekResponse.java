package com.shervin_hms_project.hms.dto.nursing;

import java.time.LocalDate;
import java.util.List;
import java.util.Map;

/** The shifts of every nurse, day by day. Leave is already taken into account in away. */
public record NurseWeekResponse(LocalDate from, LocalDate to, List<NurseRow> nurses) {

    /** schedule is the one in use on the first day, or the next one to start. It is null when there is none. */
    public record NurseRow(Long nurseProfileId, String name, WeeklySchedule schedule, List<Day> days) {
    }

    public record WeeklySchedule(Long wardId, String ward, LocalDate startsOn, LocalDate endsOn, Map<String, String> days) {
    }

    /**
     * shift is null on a day off, and scheduled is false when the nurse has no schedule yet. changed: this day differs
     * from the weekly schedule. covering: how many patients the nurse takes over that day.
     */
    public record Day(LocalDate date, boolean scheduled, String shift, Long wardId, String ward, boolean changed,
                      boolean away, int covering) {
    }
}
