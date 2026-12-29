package com.shervin_hms_project.hms.dto.admission;

/** Only the items sent are changed. */
public record UpdateDischargeChecklistRequest(
        Boolean summary,
        Boolean reconciliation,
        Boolean instructions,
        Boolean followUp,
        Boolean clearance
) {
}
