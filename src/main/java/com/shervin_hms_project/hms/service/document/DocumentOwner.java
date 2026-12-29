package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.exception.HmsDomainException;

import java.util.Objects;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

/** The one patient or the one employee that a file belongs to. */
public record DocumentOwner(Long patientId, Long employeeId) {

    public DocumentOwner {
        if ((patientId == null) == (employeeId == null)) {
            throw new HmsDomainException(BAD_REQUEST, "Give either a patient or an employee");
        }
    }

    public static DocumentOwner patient(Long patientId) {
        return new DocumentOwner(patientId, null);
    }

    public boolean isPatient() {
        return patientId != null;
    }

    public boolean owns(Document document) {
        return Objects.equals(patientId, document.getPatientId()) && Objects.equals(employeeId, document.getEmployeeId());
    }
}
