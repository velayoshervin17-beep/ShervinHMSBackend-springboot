package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.enums.DischargeStatus;

import java.time.LocalDate;
import java.time.LocalDateTime;

public record DischargeOrderResponse(
        Long id,
        Long admissionId,
        Long requestingDoctorId,
        String requestingDoctor,
        LocalDateTime requestedAt,
        String diagnosis,
        String instructions,
        String followUp,
        String medicationInstructions,
        LocalDate dischargeDate,
        DischargeStatus status,
        Checklist checklist,
        boolean readyForApproval,
        String approvedBy,
        LocalDateTime approvedAt
) {

    public record Checklist(boolean order, boolean summary, boolean reconciliation, boolean instructions,
                            boolean followUp, boolean clearance) {
    }
}
