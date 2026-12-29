package com.shervin_hms_project.hms.dto.ward;

import java.time.LocalDateTime;
import java.util.List;

/** One ward with its rooms and beds. status is AVAILABLE, CLEANING, MAINTENANCE, OCCUPIED or RESERVED. */
public record WardBedsResponse(WardResponse ward, List<RoomBeds> rooms) {

    public record RoomBeds(Long id, String number, String type, boolean active, List<BedItem> beds) {
    }

    public record BedItem(Long id, String number, String status, Occupant occupant, Reservation reservation) {
    }

    /** The request a bed is held for. Sent only to users who may view admission requests. */
    public record Reservation(Long admissionRequestId, String patientName) {
    }

    /** Sent only to users who may view admissions. nurse is null when nobody is assigned. */
    public record Occupant(Long admissionId, String admissionNo, Long patientId, String patientName,
                           LocalDateTime admittedAt, String attendingDoctor, String nurse) {
    }
}
