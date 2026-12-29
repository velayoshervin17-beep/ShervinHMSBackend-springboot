package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.PatientMatchResponse;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.enums.MatchField;
import com.shervin_hms_project.hms.enums.MatchResult;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.util.MatchKeys;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Comparator;
import java.util.EnumMap;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** Finds patient records that may be the guest who booked online. */
@Service
@RequiredArgsConstructor
public class PatientMatchService {

    private static final int MAX_MATCHES = 10;
    private static final int MIN_MATCHING_FIELDS = 2;

    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;

    private record Candidate(Patient patient, Map<MatchField, MatchResult> fields, int score, boolean sameMiddleName) {
    }

    @Transactional(readOnly = true)
    public List<PatientMatchResponse> findMatches(Long appointmentId) {
        Appointment guest = appointmentRepository.findById(appointmentId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Appointment not found"));
        if (guest.getPatient() != null) {
            throw new HmsDomainException(CONFLICT, "This appointment already belongs to a patient record");
        }
        // Two matching fields always include one of these three, so no possible match is missed.
        return patientRepository.findPossibleMatches(
                        MatchKeys.text(guest.getGuestPatientIdProvided()),
                        MatchKeys.text(guest.getGuestFirstName() + " " + guest.getGuestLastName()),
                        guest.getGuestBirthDate(),
                        MatchKeys.phone(guest.getGuestPhone())).stream()
                .map(patient -> compare(guest, patient))
                .filter(PatientMatchService::isPossible)
                .sorted(Comparator.comparingInt(Candidate::score).reversed()
                        .thenComparing(Candidate::sameMiddleName, Comparator.reverseOrder())
                        .thenComparing(candidate -> candidate.patient().getId()))
                .limit(MAX_MATCHES)
                .map(PatientMatchService::toResponse)
                .toList();
    }

    private static Candidate compare(Appointment guest, Patient patient) {
        Map<MatchField, MatchResult> fields = new EnumMap<>(MatchField.class);
        fields.put(MatchField.PATIENT_ID, result(
                MatchKeys.text(guest.getGuestPatientIdProvided()), MatchKeys.text(patient.getPatientNo())));
        fields.put(MatchField.FULL_NAME, result(
                MatchKeys.text(guest.getGuestFirstName() + " " + guest.getGuestLastName()),
                MatchKeys.text(patient.getFirstName() + " " + patient.getLastName())));
        fields.put(MatchField.BIRTH_DATE, result(guest.getGuestBirthDate(), patient.getDateOfBirth()));
        fields.put(MatchField.PHONE, result(MatchKeys.phone(guest.getGuestPhone()), MatchKeys.phone(patient.getPhone())));
        fields.put(MatchField.BLOOD_TYPE, result(
                MatchKeys.text(guest.getGuestBloodType()), MatchKeys.text(patient.getBloodType())));
        int score = fields.entrySet().stream()
                .filter(field -> field.getValue() == MatchResult.MATCHED)
                .mapToInt(field -> field.getKey().weight())
                .sum();
        boolean sameMiddleName = result(
                MatchKeys.text(guest.getGuestMiddleName()), MatchKeys.text(patient.getMiddleName())) == MatchResult.MATCHED;
        return new Candidate(patient, fields, score, sameMiddleName);
    }

    private static MatchResult result(Object guest, Object patient) {
        if (guest == null || patient == null) {
            return MatchResult.NOT_COMPARED;
        }
        return guest.equals(patient) ? MatchResult.MATCHED : MatchResult.DIFFERENT;
    }

    private static boolean isPossible(Candidate candidate) {
        return candidate.fields().get(MatchField.PATIENT_ID) == MatchResult.MATCHED
                || candidate.fields().values().stream().filter(MatchResult.MATCHED::equals).count() >= MIN_MATCHING_FIELDS;
    }

    private static PatientMatchResponse toResponse(Candidate candidate) {
        Patient patient = candidate.patient();
        return new PatientMatchResponse(patient.getId(), patient.getPatientNo(), PersonNames.of(patient),
                patient.getDateOfBirth(), patient.getPhone(), patient.getBloodType(), candidate.score(), candidate.fields());
    }
}
