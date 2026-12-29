package com.shervin_hms_project.hms.dto.admission;

import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Room;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.Sex;

import java.util.List;

/** What staff choose from when they assign a bed. */
public record FreeBedsResponse(List<FreeBed> beds) {

    /** Where the bed is and what helps to judge if it suits the patient. roommates has the sex of each patient now in the room. */
    public record FreeBed(Long id, String number, String room, String roomType, Long wardId, String ward,
                          String wardType, String floor, List<Sex> roommates) {

        public static FreeBed of(Bed bed, List<Sex> roommates) {
            Room room = bed.getRoom();
            Ward ward = room.getWard();
            return new FreeBed(bed.getId(), bed.getNumber(), room.getNumber(), room.getType(),
                    ward.getId(), ward.getName(), ward.getType(), ward.getFloor(), roommates);
        }
    }
}
