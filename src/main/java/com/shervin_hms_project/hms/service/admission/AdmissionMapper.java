package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.AdmissionResponse;
import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.admission.NurseAssignmentResponse;
import com.shervin_hms_project.hms.dto.admission.PatientSummary;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.enums.DischargeStatus;
import com.shervin_hms_project.hms.repository.DischargeRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.service.nursing.NurseDutyService;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Builds admission answers with the names a list needs, so a screen makes no call per row. */
@Component
@RequiredArgsConstructor
public class AdmissionMapper {

    private final NurseAssignmentRepository nurseAssignmentRepository;
    private final DischargeRepository dischargeRepository;
    private final NurseDutyService dutyService;

    public AdmissionResponse toResponse(Admission admission) {
        return toResponses(List.of(admission)).getFirst();
    }

    public List<AdmissionResponse> toResponses(List<Admission> admissions) {
        List<Long> ids = admissions.stream().map(Admission::getId).toList();
        Map<Long, List<NurseAssignmentResponse>> nurses = nurseAssignmentRepository
                .findByAdmissionIdInAndActiveTrue(ids).stream()
                .map(this::toResponse)
                .collect(Collectors.groupingBy(NurseAssignmentResponse::admissionId));
        Set<Long> dischargeRequested = dischargeRepository.findAdmissionIdsByStatus(ids, DischargeStatus.REQUESTED);
        Map<Long, List<String>> onDuty = dutyService.namesNow(ids);
        return admissions.stream()
                .map(admission -> toResponse(admission, nurses.getOrDefault(admission.getId(), List.of()), onDuty.get(admission.getId()),
                        dischargeRequested.contains(admission.getId())))
                .toList();
    }

    public NurseAssignmentResponse toResponse(NurseAssignment assignment) {
        return new NurseAssignmentResponse(
                assignment.getId(),
                assignment.getNurseProfile().getId(),
                assignment.getAdmission().getId(),
                assignment.getAssignedBy().getId(),
                assignment.getShift(),
                assignment.getAssignedAt(),
                assignment.getEndedAt(),
                Boolean.TRUE.equals(assignment.getActive()),
                PersonNames.of(assignment.getNurseProfile().getEmployee()),
                PersonNames.of(assignment.getAssignedBy()),
                assignment.getStartsOn()
        );
    }

    private AdmissionResponse toResponse(Admission admission, List<NurseAssignmentResponse> nurses, List<String> nursesOnDuty,
                                         boolean dischargeRequested) {
        Department department = admission.getDepartment();
        return new AdmissionResponse(
                admission.getId(),
                admission.getAdmissionNo(),
                admission.getPatient().getId(),
                admission.getAdmissionRequest() == null ? null : admission.getAdmissionRequest().getId(),
                admission.getAttendingDoctor().getId(),
                admission.getBed().getId(),
                admission.getWard().getId(),
                admission.getStatus(),
                admission.getAdmittedAt(),
                admission.getDischargedAt(),
                admission.getDischargeReason(),
                admission.getDischargeAuthorizedBy() == null ? null : admission.getDischargeAuthorizedBy().getId(),
                PatientSummary.of(admission.getPatient()),
                PersonNames.of(admission.getAttendingDoctor().getEmployee()),
                department == null ? null : department.getId(),
                department == null ? null : department.getName(),
                admission.getType(),
                admission.getReason(),
                admission.getProvisionalDiagnosis(),
                admission.getInstructions(),
                BedLocation.of(admission.getBed()),
                nurses,
                nursesOnDuty,
                dischargeRequested
        );
    }
}
