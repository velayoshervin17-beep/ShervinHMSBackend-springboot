package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.enums.DoseState;
import com.shervin_hms_project.hms.enums.MedicationOrderStatus;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.junit.jupiter.api.Assertions.assertEquals;

class MedicationDoseStateTest {

    private static final LocalDateTime NOW = LocalDateTime.of(2026, 12, 18, 23, 30);

    @Test
    void followsTheDueAndOverdueWindows() {
        assertEquals(DoseState.OVERDUE, state(NOW.minusMinutes(31)));
        assertEquals(DoseState.DUE, state(NOW.minusMinutes(30)));
        assertEquals(DoseState.DUE, state(NOW.plusMinutes(60)));
        assertEquals(DoseState.UPCOMING, state(NOW.plusMinutes(61)));
    }

    @Test
    void anOrderOnHoldIsNeverOverdue() {
        assertEquals(DoseState.ON_HOLD,
                MedicationServiceImpl.doseState(MedicationOrderStatus.ON_HOLD, NOW.minusHours(5), NOW));
    }

    private DoseState state(LocalDateTime scheduledAt) {
        return MedicationServiceImpl.doseState(MedicationOrderStatus.ACTIVE, scheduledAt, NOW);
    }
}
