package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.dto.patient.MedicalHistoryRequest;
import com.shervin_hms_project.hms.dto.patient.MedicalHistoryResponse;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyRequest;
import com.shervin_hms_project.hms.dto.patient.PatientAllergyResponse;
import com.shervin_hms_project.hms.dto.patient.PatientFlagRequest;
import com.shervin_hms_project.hms.dto.patient.PatientFlagResponse;

import java.util.List;

public interface PatientMedicalRecordService {

    List<PatientAllergyResponse> getAllergies(Long patientId, boolean includeInactive);

    PatientAllergyResponse addAllergy(Long patientId, PatientAllergyRequest request);

    PatientAllergyResponse updateAllergy(Long patientId, Long allergyId, PatientAllergyRequest request);

    List<PatientFlagResponse> getFlags(Long patientId, boolean includeInactive);

    PatientFlagResponse addFlag(Long patientId, PatientFlagRequest request);

    PatientFlagResponse updateFlag(Long patientId, Long flagId, PatientFlagRequest request);

    List<MedicalHistoryResponse> getMedicalHistory(Long patientId);

    MedicalHistoryResponse addMedicalHistory(Long patientId, MedicalHistoryRequest request);

    MedicalHistoryResponse updateMedicalHistory(Long patientId, Long historyId, MedicalHistoryRequest request);
}
