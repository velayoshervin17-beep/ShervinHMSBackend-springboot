package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Room;

/** Where a bed is, with the names a screen shows. */
public record BedLocation(Long wardId, String ward, String room, Long bedId, String bed) {

    public static BedLocation of(Bed bed) {
        if (bed == null) {
            return null;
        }
        Room room = bed.getRoom();
        return new BedLocation(room.getWard().getId(), room.getWard().getName(), room.getNumber(), bed.getId(), bed.getNumber());
    }
}
