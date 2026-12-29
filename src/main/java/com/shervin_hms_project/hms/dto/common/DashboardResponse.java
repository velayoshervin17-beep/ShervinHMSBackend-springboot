package com.shervin_hms_project.hms.dto.common;

/** Hospital totals for today. A total is null when the user may not view its module. */
public record DashboardResponse(
        Long inpatients,
        Integer occupiedBeds,
        Integer totalBeds,
        Long appointmentsToday,
        Long openAdmissionRequests,
        Long openPatientAlerts
) {
}
