package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.dto.nursing.NurseCoverResponse;
import com.shervin_hms_project.hms.dto.nursing.SaveNurseCoversRequest;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.NurseCoverChangedEvent;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseCoverRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.inpatient.InpatientRecordSupport;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

/** Nurses who take a patient for one shift. The assigned nurse has the patient again after it. */
@Service
@RequiredArgsConstructor
public class NurseCoverService {

    private static final int MAX_DAYS_AHEAD = 60;

    private final NurseCoverRepository coverRepository;
    private final NurseAssignmentRepository assignmentRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final StaffAbsenceRepository absenceRepository;
    private final UserRepository userRepository;
    private final NurseDutyService dutyService;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;

    /** Choosing a nurse for a shift that already has a cover replaces that cover. */
    @Transactional
    public List<NurseCoverResponse> save(SaveNurseCoversRequest request) {
        StaffAbsence absence = request.absenceId() == null ? null : absenceRepository.findById(request.absenceId())
                .filter(row -> row.getStatus() == StaffAbsenceStatus.ACTIVE)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active leave not found"));
        Map<Long, Admission> admissions = request.entries().stream().map(SaveNurseCoversRequest.Entry::admissionId).distinct().sorted()
                .collect(Collectors.toMap(id -> id, support::lockActiveAdmission));
        LocalDate first = request.entries().stream().map(SaveNurseCoversRequest.Entry::date).min(Comparator.naturalOrder()).orElseThrow();
        LocalDate last = request.entries().stream().map(SaveNurseCoversRequest.Entry::date).max(Comparator.naturalOrder()).orElseThrow();
        request.entries().forEach(NurseCoverService::requireOpenShift);
        NurseDuty duty = dutyService.load(admissions.keySet(), first, last);

        List<NurseCover> replaced = new ArrayList<>();
        List<NurseCover> chosen = new ArrayList<>();
        for (SaveNurseCoversRequest.Entry entry : request.entries()) {
            Admission admission = admissions.get(entry.admissionId());
            NurseProfile nurse = nurseProfileRepository.findById(entry.nurseProfileId())
                    .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                    .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active nurse profile not found"));
            NurseAssignment assignment = entry.assignmentId() == null ? null : findAssignment(entry);
            requireAvailable(nurse, admission.getWard(), assignment, entry, duty);
            duty.covers(admission.getId()).stream()
                    .filter(cover -> cover.getDate().equals(entry.date()) && cover.getShift().equals(entry.shift()))
                    .filter(cover -> Objects.equals(cover.getAssignment() == null ? null : cover.getAssignment().getId(), entry.assignmentId()))
                    .forEach(replaced::add);
            chosen.add(NurseCover.builder().admission(admission).assignment(assignment).nurseProfile(nurse)
                    .date(entry.date()).shift(entry.shift())
                    .absence(absence != null && absence.includes(entry.date()) ? absence : null).build());
        }
        end(replaced);
        List<NurseCover> saved = coverRepository.saveAll(chosen);
        saved.forEach(cover -> support.audit("NURSE_ASSIGNMENTS", "ASSIGN_NURSE_COVER", "NURSE_COVER", cover.getId(), cover.getAdmission(),
                Map.of(), Map.of("nurseProfileId", cover.getNurseProfile().getId(), "date", cover.getDate().toString(), "shift", cover.getShift())));
        tellNurses(saved, false);
        return saved.stream().map(NurseCoverService::toResponse).toList();
    }

    private static void requireOpenShift(SaveNurseCoversRequest.Entry entry) {
        ShiftValues.require(entry.shift());
        LocalDateTime now = LocalDateTime.now();
        if (!NursingSchedule.shiftEnd(entry.date(), entry.shift()).isAfter(now)) {
            throw new HmsDomainException(BAD_REQUEST, "The " + ShiftValues.describe(entry.date(), entry.shift()) + " is already over");
        }
        if (entry.date().isAfter(now.toLocalDate().plusDays(MAX_DAYS_AHEAD))) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a date within the next " + MAX_DAYS_AHEAD + " days");
        }
    }

    private NurseAssignment findAssignment(SaveNurseCoversRequest.Entry entry) {
        return assignmentRepository.findById(entry.assignmentId())
                .filter(assignment -> Boolean.TRUE.equals(assignment.getActive())
                        && assignment.getAdmission().getId().equals(entry.admissionId())
                        && NurseDuty.isFor(assignment, entry.date(), entry.shift()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "This assignment is not for the "
                        + ShiftValues.describe(entry.date(), entry.shift())));
    }

    private static void requireAvailable(NurseProfile nurse, Ward ward, NurseAssignment assignment, SaveNurseCoversRequest.Entry entry,
                                         NurseDuty duty) {
        String name = PersonNames.of(nurse.getEmployee());
        if (assignment != null && assignment.getNurseProfile().getId().equals(nurse.getId())) {
            throw new HmsDomainException(CONFLICT, name + " is the assigned nurse. Choose someone else to cover");
        }
        if (duty.calendar().isAway(nurse, entry.date())) {
            throw new HmsDomainException(CONFLICT, name + " is away on " + ShiftValues.describe(entry.date(), entry.shift()));
        }
        if (!duty.calendar().isInWard(nurse, entry.date(), ward)) {
            throw new HmsDomainException(CONFLICT, "%s belongs to %s that day. To lend them to %s, change that day in Nurse schedules first".formatted(
                    name, duty.calendar().wardOn(nurse, entry.date()).map(Ward::getName).orElseThrow(), ward.getName()));
        }
        boolean hasPatient = duty.on(entry.admissionId(), entry.date(), entry.shift()).stream()
                .filter(onDuty -> onDuty.nurse().getId().equals(nurse.getId()))
                .anyMatch(onDuty -> !Objects.equals(onDuty.assignment() == null ? null : onDuty.assignment().getId(), entry.assignmentId()));
        if (hasPatient) {
            throw new HmsDomainException(CONFLICT, name + " already has this patient on " + ShiftValues.describe(entry.date(), entry.shift()));
        }
    }

    @Transactional
    public NurseCoverResponse end(Long coverId) {
        NurseCover cover = coverRepository.findById(coverId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Cover not found"));
        if (!Boolean.TRUE.equals(cover.getActive())) {
            throw new HmsDomainException(CONFLICT, "This cover has already ended");
        }
        end(List.of(cover));
        return toResponse(cover);
    }

    /** Ends what is still to come for an admission that is closed or moved to another ward. */
    @Transactional
    public void endOfAdmission(Long admissionId) {
        end(coverRepository.findByActiveTrueAndAdmissionIdAndDateGreaterThanEqual(admissionId, today()));
    }

    @Transactional
    public void endOfAssignment(Long assignmentId) {
        end(coverRepository.findByActiveTrueAndAssignmentIdAndDateGreaterThanEqual(assignmentId, today()));
    }

    /** Ends the covers a leave no longer needs. A cancelled leave needs none. */
    @Transactional
    public void endNotNeededBy(StaffAbsence absence) {
        end(coverRepository.findByActiveTrueAndAbsenceIdAndDateGreaterThanEqual(absence.getId(), today()).stream()
                .filter(cover -> absence.getStatus() != StaffAbsenceStatus.ACTIVE || !absence.includes(cover.getDate()))
                .toList());
    }

    private void end(List<NurseCover> covers) {
        if (covers.isEmpty()) {
            return;
        }
        covers.forEach(cover -> {
            cover.setActive(false);
            support.audit("NURSE_ASSIGNMENTS", "END_NURSE_COVER", "NURSE_COVER", cover.getId(), cover.getAdmission(),
                    Map.of("active", true), Map.of("active", false));
        });
        coverRepository.saveAllAndFlush(covers);
        tellNurses(covers, true);
    }

    /** One message for each nurse and shift, however many patients it is about. */
    private void tellNurses(List<NurseCover> covers, boolean ended) {
        record NurseShift(Long employeeId, LocalDate date, String shift) {
        }
        Long triggeredBy = currentUserService.requireUser().getId();
        covers.stream().collect(Collectors.groupingBy(cover -> new NurseShift(cover.getNurseProfile().getEmployee().getId(),
                cover.getDate(), cover.getShift()), LinkedHashMap::new, Collectors.toList())).forEach((shift, rows) ->
                eventPublisher.publishEvent(new NurseCoverChangedEvent(rows.getFirst().getId(), rows.size(),
                        ShiftValues.describe(shift.date(), shift.shift()), ended,
                        userRepository.findByEmployeeIdAndIsActiveTrue(shift.employeeId()).map(User::getId).orElse(null), triggeredBy)));
    }

    private static LocalDate today() {
        return NursingSchedule.shiftDay(LocalDateTime.now());
    }

    private static NurseCoverResponse toResponse(NurseCover cover) {
        return new NurseCoverResponse(cover.getId(), cover.getAdmission().getId(),
                cover.getAssignment() == null ? null : cover.getAssignment().getId(), cover.getNurseProfile().getId(),
                PersonNames.of(cover.getNurseProfile().getEmployee()), cover.getDate(), cover.getShift(), Boolean.TRUE.equals(cover.getActive()));
    }
}
