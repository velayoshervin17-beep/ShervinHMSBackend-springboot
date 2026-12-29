package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.dto.patient.PatientPageResponse;
import com.shervin_hms_project.hms.dto.patient.PatientResponse;
import com.shervin_hms_project.hms.dto.patient.RegisterPatientRequest;
import com.shervin_hms_project.hms.dto.patient.UpdatePatientRequest;

public interface PatientService {

    PatientResponse register(RegisterPatientRequest request);

    PatientResponse update(Long patientId, UpdatePatientRequest request);

    PatientResponse get(Long patientId);

    PatientPageResponse search(String query, int page, int size);
}
