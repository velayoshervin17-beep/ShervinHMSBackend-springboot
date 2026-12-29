package com.shervin_hms_project.hms.dto.ward;

public record WardResponse(
        Long id,
        String name,
        String floor,
        String type,
        boolean active,
        int rooms,
        int beds,
        int occupied,
        int reserved,
        int available,
        int cleaning,
        int maintenance
) {
}
