package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.entity.Patient;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Path;
import jakarta.persistence.criteria.Predicate;

/** Finds the patient of an admission or a request by name, in either order, or by patient number. */
final class PatientSearch {

    private PatientSearch() {
    }

    static Predicate matches(CriteriaBuilder cb, Path<Patient> patient, String text) {
        String pattern = "%" + text.trim().toLowerCase() + "%";
        return cb.or(
                cb.like(cb.lower(patient.get("patientNo")), pattern),
                cb.like(cb.lower(cb.concat(cb.concat(patient.get("firstName"), " "), patient.get("lastName"))), pattern),
                cb.like(cb.lower(cb.concat(cb.concat(patient.get("lastName"), " "), patient.get("firstName"))), pattern));
    }
}
