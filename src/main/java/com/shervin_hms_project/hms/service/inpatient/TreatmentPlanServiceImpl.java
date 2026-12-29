package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.TreatmentPlan;
import com.shervin_hms_project.hms.enums.TreatmentPlanStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.TreatmentPlanRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;

@Service
@RequiredArgsConstructor
public class TreatmentPlanServiceImpl implements TreatmentPlanService {

    private final TreatmentPlanRepository treatmentPlanRepository;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public TreatmentPlanResponse save(Long admissionId, SaveTreatmentPlanRequest request) {
        if (request.status() == TreatmentPlanStatus.SUPERSEDED) {
            throw new HmsDomainException(BAD_REQUEST, "SUPERSEDED is set by the system");
        }
        Admission admission = support.lockActiveAdmission(admissionId);
        DoctorProfile doctor = currentUserService.requireResponsibleDoctor(request.doctorProfileId());

        TreatmentPlan previous = treatmentPlanRepository
                .findFirstByAdmissionIdOrderByVersionDesc(admissionId)
                .orElse(null);
        if (previous != null) {
            previous.setStatus(TreatmentPlanStatus.SUPERSEDED);
            treatmentPlanRepository.save(previous);
        }

        String changeNote = TextValues.trimToNull(request.changeNote());
        TreatmentPlan saved = treatmentPlanRepository.save(TreatmentPlan.builder()
                .admission(admission)
                .version(previous == null ? 1 : previous.getVersion() + 1)
                .diagnosis(request.diagnosis().trim())
                .goals(TextValues.trimToNull(request.goals()))
                .instructions(TextValues.trimToNull(request.instructions()))
                .expectedDuration(TextValues.trimToNull(request.expectedDuration()))
                .reviewDate(request.reviewDate())
                .changeNote(changeNote == null && previous == null ? "Initial plan" : changeNote)
                .status(request.status() == null ? TreatmentPlanStatus.ACTIVE : request.status())
                .doctorProfile(doctor)
                .build());

        support.audit("TREATMENT_PLANS", "SAVE_TREATMENT_PLAN", "TREATMENT_PLAN", saved.getId(), admission,
                previous == null ? Map.of() : Map.of("version", previous.getVersion()),
                Map.of("version", saved.getVersion(), "status", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TreatmentPlanResponse> getVersions(Long admissionId) {
        support.findAdmission(admissionId);
        return treatmentPlanRepository.findByAdmissionIdOrderByVersionDesc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    private TreatmentPlanResponse toResponse(TreatmentPlan plan) {
        return new TreatmentPlanResponse(
                plan.getId(),
                plan.getAdmission().getId(),
                plan.getVersion(),
                plan.getDiagnosis(),
                plan.getGoals(),
                plan.getInstructions(),
                plan.getExpectedDuration(),
                plan.getReviewDate(),
                plan.getChangeNote(),
                plan.getStatus(),
                plan.getDoctorProfile().getId(),
                PersonNames.of(plan.getDoctorProfile().getEmployee()),
                plan.getCreatedAt()
        );
    }
}
