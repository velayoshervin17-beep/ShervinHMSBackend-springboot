package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.inpatient.VitalSignResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.VitalSign;
import com.shervin_hms_project.hms.enums.CareActivityStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.VitalSignRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class VitalSignServiceImpl implements VitalSignService {

    private final VitalSignRepository vitalSignRepository;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public VitalSignResponse record(Long admissionId, RecordVitalSignRequest request) {
        if (request.diastolic() >= request.systolic()) {
            throw new HmsDomainException(BAD_REQUEST, "Systolic pressure must be higher than diastolic pressure");
        }
        Admission admission = support.lockActiveAdmission(admissionId);
        User user = currentUserService.requireUser();
        LocalDateTime now = LocalDateTime.now();

        VitalSign saved = vitalSignRepository.save(VitalSign.builder()
                .admission(admission)
                .recordedAt(now)
                .systolic(request.systolic())
                .diastolic(request.diastolic())
                .heartRate(request.heartRate())
                .respiratoryRate(request.respiratoryRate())
                .temperature(request.temperature())
                .spo2(request.spo2())
                .painScore(request.painScore())
                .weightKg(request.weightKg())
                .notes(TextValues.trimToNull(request.notes()))
                .recordedBy(user)
                .build());

        support.addActivity(admission, user, now, "Vital signs recorded",
                "T %s °C, HR %d, SpO₂ %d%%".formatted(saved.getTemperature(), saved.getHeartRate(), saved.getSpo2()),
                CareActivityStatus.COMPLETED);
        support.audit("VITAL_SIGNS", "RECORD_VITAL_SIGNS", "VITAL_SIGN", saved.getId(), admission,
                Map.of(), Map.of("admissionId", admissionId));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<VitalSignResponse> getHistory(Long admissionId) {
        support.findAdmission(admissionId);
        return vitalSignRepository.findByAdmissionIdOrderByRecordedAtDescIdDesc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public VitalSignResponse getLatest(Long admissionId) {
        support.findAdmission(admissionId);
        return vitalSignRepository.findFirstByAdmissionIdOrderByRecordedAtDescIdDesc(admissionId)
                .map(this::toResponse)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "No vital signs recorded yet"));
    }

    private VitalSignResponse toResponse(VitalSign vital) {
        return new VitalSignResponse(
                vital.getId(),
                vital.getAdmission().getId(),
                vital.getRecordedAt(),
                vital.getSystolic() + "/" + vital.getDiastolic(),
                vital.getSystolic(),
                vital.getDiastolic(),
                vital.getHeartRate(),
                vital.getRespiratoryRate(),
                vital.getTemperature(),
                vital.getSpo2(),
                vital.getPainScore(),
                vital.getWeightKg(),
                vital.getNotes(),
                vital.getRecordedBy().getId(),
                PersonNames.of(vital.getRecordedBy())
        );
    }
}
