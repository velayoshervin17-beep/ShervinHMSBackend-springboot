package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.BedStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.AdmissionRequestRepository;
import com.shervin_hms_project.hms.repository.BedRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

/** The one check for "can a patient go into this bed", used by admissions, transfers and reservations. */
@Component
@RequiredArgsConstructor
public class BedAvailability {

    private final BedRepository bedRepository;
    private final AdmissionRepository admissionRepository;
    private final AdmissionRequestRepository admissionRequestRepository;

    /** Every bed a new patient could take now. A bed held for the given request is included. */
    public List<Bed> freeBeds(Long forRequestId) {
        return bedRepository.findFree(forRequestId == null ? 0 : forRequestId);
    }

    /** Locks the bed. A bed held for the given request counts as free for that request only. */
    public Bed lockFreeBed(Long bedId, Long forRequestId) {
        Bed bed = bedRepository.findByIdForUpdate(bedId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Bed not found"));
        if (admissionRepository.existsByBedIdAndStatus(bedId, AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "Bed is already occupied by another patient");
        }
        if (admissionRequestRepository.findByReservedBedId(bedId)
                .filter(request -> !request.getId().equals(forRequestId)).isPresent()) {
            throw new HmsDomainException(CONFLICT, "Bed is reserved for another patient");
        }
        if (bed.getStatus() != BedStatus.AVAILABLE || !Boolean.TRUE.equals(bed.getRoom().getActive())
                || !Boolean.TRUE.equals(bed.getRoom().getWard().getActive())) {
            throw new HmsDomainException(CONFLICT, "Bed is not available");
        }
        return bed;
    }
}
