package com.shervin_hms_project.hms.dto.inpatient;

import com.shervin_hms_project.hms.enums.DoseState;

import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;

/** Medication administration record for one day. */
public record MarResponse(
        Long admissionId,
        LocalDate date,
        List<MarOrder> orders
) {

    public record MarOrder(MedicationOrderResponse order, List<MarDose> doses) {
    }

    public record MarDose(LocalTime scheduledTime, DoseState state, MedicationAdministrationResponse administration) {
    }
}
