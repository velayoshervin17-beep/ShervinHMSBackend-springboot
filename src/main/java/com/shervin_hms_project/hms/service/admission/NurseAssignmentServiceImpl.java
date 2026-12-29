package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admission.AssignNurseRequest;
import com.shervin_hms_project.hms.dto.admission.NurseAssignmentResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.NurseSchedule;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.NurseAssignedEvent;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.nursing.NurseCalendar;
import com.shervin_hms_project.hms.service.nursing.NurseCoverService;
import com.shervin_hms_project.hms.service.nursing.NurseDutyService;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.List;
import java.util.Locale;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

@Service
@RequiredArgsConstructor
public class NurseAssignmentServiceImpl implements NurseAssignmentService {

    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private final NurseAssignmentRepository nurseAssignmentRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final AdmissionRepository admissionRepository;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AdmissionMapper admissionMapper;
    private final AuditService auditService;
    private final NurseDutyService dutyService;
    private final NurseCoverService coverService;

    @Override
    @Transactional
    public NurseAssignmentResponse assign(Long admissionId, AssignNurseRequest request) {
        Admission admission = admissionRepository.findById(admissionId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Admission not found"));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new HmsDomainException(CONFLICT, "Nurses can only be assigned to active admissions");
        }

        NurseProfile nurse = nurseProfileRepository.findById(request.nurseProfileId())
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active nurse profile not found"));

        User assignedBy = currentUserService.requireUser();

        String shift = trimToNull(request.shift());
        if (nurseAssignmentRepository.findByAdmissionIdAndActiveTrue(admission.getId()).stream()
                .filter(other -> other.getNurseProfile().getId().equals(nurse.getId()))
                .anyMatch(other -> shift == null || NursingSchedule.covers(other.getShift(), shift))) {
            throw new HmsDomainException(CONFLICT, "Nurse is already actively assigned to this admission");
        }
        requireAtWork(nurse, admission.getWard(), shift, request.startsOn());

        NurseAssignment saved = nurseAssignmentRepository.save(NurseAssignment.builder()
                .nurseProfile(nurse)
                .admission(admission)
                .assignedBy(assignedBy)
                .shift(shift)
                .startsOn(request.startsOn())
                .assignedAt(LocalDateTime.now())
                .active(true)
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("NURSE_ASSIGNMENTS")
                .action("ASSIGN_NURSE")
                .entityType("NURSE_ASSIGNMENT")
                .entityId(saved.getId())
                .description("Assigned nurse profile " + nurse.getId() + " to admission " + admission.getId())
                .newValues(Map.of(
                        "nurseProfileId", nurse.getId(),
                        "admissionId", admission.getId(),
                        "assignedByUserId", assignedBy.getId()))
                .build());

        Long nurseUserId = userRepository.findByEmployeeIdAndIsActiveTrue(nurse.getEmployee().getId())
                .map(User::getId)
                .orElse(null);
        eventPublisher.publishEvent(new NurseAssignedEvent(
                admission.getId(), admission.getAdmissionNo(), nurseUserId, assignedBy.getId()));

        return admissionMapper.toResponse(saved);
    }

    /** The nurse has to belong to the patient's ward, not be away on the first day, and on some day in this shift. Later days off only leave a gap. */
    private void requireAtWork(NurseProfile nurse, Ward ward, String shift, LocalDate startsOn) {
        LocalDate today = LocalDate.now();
        if (startsOn != null && startsOn.isBefore(today)) {
            throw new HmsDomainException(BAD_REQUEST, "The first day cannot be in the past");
        }
        LocalDate firstDay = startsOn == null ? today : startsOn;
        NurseCalendar calendar = dutyService.calendar(firstDay, firstDay);
        calendar.absenceOn(nurse, firstDay).ifPresent(absence -> {
            throw new HmsDomainException(CONFLICT, "%s is away until %s. Choose a later first day".formatted(
                    PersonNames.of(nurse.getEmployee()), absence.getLastDay().format(DAY)));
        });
        calendar.scheduleOn(nurse, firstDay).map(NurseSchedule::getWard).filter(own -> !own.getId().equals(ward.getId())).ifPresent(own -> {
            throw new HmsDomainException(CONFLICT, "%s works in %s. Choose a nurse of %s".formatted(
                    PersonNames.of(nurse.getEmployee()), own.getName(), ward.getName()));
        });
        if (shift != null && calendar.scheduleOn(nurse, firstDay)
                .filter(schedule -> schedule.getDays().values().stream().noneMatch(works -> NursingSchedule.covers(shift, works)))
                .isPresent()) {
            throw new HmsDomainException(CONFLICT, PersonNames.of(nurse.getEmployee()) + " does not work the "
                    + NursingSchedule.shiftName(shift) + " shift. They can cover it for one day instead");
        }
    }

    @Override
    @Transactional
    public NurseAssignmentResponse endAssignment(Long assignmentId) {
        NurseAssignment assignment = nurseAssignmentRepository.findById(assignmentId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Nurse assignment not found"));
        if (!Boolean.TRUE.equals(assignment.getActive())) {
            throw new HmsDomainException(CONFLICT, "Nurse assignment is already ended");
        }

        assignment.setActive(false);
        assignment.setEndedAt(LocalDateTime.now());
        NurseAssignment saved = nurseAssignmentRepository.save(assignment);

        auditService.log(AuditLogRequest.builder()
                .module("NURSE_ASSIGNMENTS")
                .action("END_NURSE_ASSIGNMENT")
                .entityType("NURSE_ASSIGNMENT")
                .entityId(saved.getId())
                .description("Ended nurse assignment " + saved.getId())
                .newValues(Map.of("active", false))
                .build());
        coverService.endOfAssignment(saved.getId());

        return admissionMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NurseAssignmentResponse> getByAdmission(Long admissionId, boolean includeEnded) {
        return (includeEnded
                ? nurseAssignmentRepository.findByAdmissionIdOrderByAssignedAtDescIdDesc(admissionId)
                : nurseAssignmentRepository.findByAdmissionIdAndActiveTrue(admissionId)).stream()
                .map(admissionMapper::toResponse)
                .toList();
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
