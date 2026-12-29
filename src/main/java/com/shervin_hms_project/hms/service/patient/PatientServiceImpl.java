package com.shervin_hms_project.hms.service.patient;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.patient.PatientPageResponse;
import com.shervin_hms_project.hms.dto.patient.PatientResponse;
import com.shervin_hms_project.hms.dto.patient.RegisterPatientRequest;
import com.shervin_hms_project.hms.dto.patient.UpdatePatientRequest;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;

import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class PatientServiceImpl implements PatientService {

    private static final int MAX_PAGE_SIZE = 200;

    private final PatientRepository patientRepository;
    private final AuditService auditService;

    @Override
    @Transactional
    public PatientResponse register(RegisterPatientRequest request) {
        Patient patient = Patient.builder()
                .patientNo("PT-TEMP-" + UUID.randomUUID().toString().substring(0, 18))
                .firstName(request.firstName().trim())
                .lastName(request.lastName().trim())
                .middleName(TextValues.trimToNull(request.middleName()))
                .middleInitial(TextValues.trimToNull(request.middleInitial()))
                .suffix(TextValues.trimToNull(request.suffix()))
                .dateOfBirth(request.dateOfBirth())
                .sex(request.sex())
                .phone(request.phone().trim())
                .address(TextValues.trimToNull(request.address()))
                .emergencyContact(TextValues.trimToNull(request.emergencyContact()))
                .emergencyContactPhone(TextValues.trimToNull(request.emergencyContactPhone()))
                .bloodType(TextValues.trimToNull(request.bloodType()))
                .build();

        Patient saved = patientRepository.save(patient);
        saved.setPatientNo("PT-%06d".formatted(saved.getId()));
        saved = patientRepository.save(saved);

        auditService.log(AuditLogRequest.builder()
                .module("PATIENTS")
                .action("REGISTER_PATIENT")
                .entityType("PATIENT")
                .entityId(saved.getId())
                .description("Registered patient " + saved.getPatientNo())
                .newValues(Map.of("patientNo", saved.getPatientNo(), "status", saved.getStatus().name()))
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional
    public PatientResponse update(Long patientId, UpdatePatientRequest request) {
        Patient patient = findPatient(patientId);
        Map<String, Object> before = snapshot(patient);

        patient.setFirstName(request.firstName().trim());
        patient.setLastName(request.lastName().trim());
        patient.setMiddleName(TextValues.trimToNull(request.middleName()));
        patient.setMiddleInitial(TextValues.trimToNull(request.middleInitial()));
        patient.setSuffix(TextValues.trimToNull(request.suffix()));
        patient.setDateOfBirth(request.dateOfBirth());
        patient.setSex(request.sex());
        patient.setPhone(request.phone().trim());
        patient.setAddress(TextValues.trimToNull(request.address()));
        patient.setEmergencyContact(TextValues.trimToNull(request.emergencyContact()));
        patient.setEmergencyContactPhone(TextValues.trimToNull(request.emergencyContactPhone()));
        patient.setBloodType(TextValues.trimToNull(request.bloodType()));
        patient.setStatus(request.status());
        Patient saved = patientRepository.save(patient);

        // Only the fields that changed are audited, not the whole patient record.
        Map<String, Object> oldValues = new LinkedHashMap<>();
        Map<String, Object> newValues = new LinkedHashMap<>();
        snapshot(saved).forEach((field, value) -> {
            if (!value.equals(before.get(field))) {
                oldValues.put(field, before.get(field));
                newValues.put(field, value);
            }
        });

        auditService.log(AuditLogRequest.builder()
                .module("PATIENTS")
                .action("UPDATE_PATIENT")
                .entityType("PATIENT")
                .entityId(saved.getId())
                .description("Updated patient " + saved.getPatientNo())
                .oldValues(oldValues)
                .newValues(newValues)
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public PatientResponse get(Long patientId) {
        return toResponse(findPatient(patientId));
    }

    @Override
    @Transactional(readOnly = true)
    public PatientPageResponse search(String query, int page, int size) {
        PageRequest pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE),
                Sort.by("lastName", "firstName", "id"));
        String text = TextValues.trimToNull(query);
        Page<Patient> result = text == null
                ? patientRepository.findAll(pageable)
                : patientRepository.search("%" + text.toLowerCase() + "%", pageable);

        return new PatientPageResponse(
                result.getContent().stream().map(this::toResponse).toList(),
                result.getNumber(),
                result.getSize(),
                result.getTotalElements(),
                result.getTotalPages());
    }

    private Patient findPatient(Long patientId) {
        return patientRepository.findById(patientId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient not found"));
    }

    private Map<String, Object> snapshot(Patient patient) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("firstName", patient.getFirstName());
        values.put("lastName", patient.getLastName());
        values.put("middleName", orEmpty(patient.getMiddleName()));
        values.put("middleInitial", orEmpty(patient.getMiddleInitial()));
        values.put("suffix", orEmpty(patient.getSuffix()));
        values.put("dateOfBirth", patient.getDateOfBirth());
        values.put("sex", patient.getSex());
        values.put("phone", patient.getPhone());
        values.put("address", orEmpty(patient.getAddress()));
        values.put("emergencyContact", orEmpty(patient.getEmergencyContact()));
        values.put("emergencyContactPhone", orEmpty(patient.getEmergencyContactPhone()));
        values.put("bloodType", orEmpty(patient.getBloodType()));
        values.put("status", patient.getStatus());
        return values;
    }

    private String orEmpty(String value) {
        return value == null ? "" : value;
    }

    private PatientResponse toResponse(Patient patient) {
        return new PatientResponse(
                patient.getId(),
                patient.getPatientNo(),
                patient.getFirstName(),
                patient.getLastName(),
                patient.getMiddleName(),
                patient.getMiddleInitial(),
                patient.getSuffix(),
                PersonNames.of(patient),
                patient.getDateOfBirth(),
                patient.getSex(),
                patient.getPhone(),
                patient.getAddress(),
                patient.getEmergencyContact(),
                patient.getEmergencyContactPhone(),
                patient.getBloodType(),
                patient.getStatus(),
                patient.getRegisteredOn()
        );
    }
}
