package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.staff.CoverNeed;
import com.shervin_hms_project.hms.dto.staff.DeclineLeaveRequest;
import com.shervin_hms_project.hms.dto.staff.DoctorAbsence;
import com.shervin_hms_project.hms.dto.staff.MyLeaveResponse;
import com.shervin_hms_project.hms.dto.staff.RequestLeaveRequest;
import com.shervin_hms_project.hms.dto.staff.SaveStaffAbsenceRequest;
import com.shervin_hms_project.hms.dto.staff.StaffAbsenceResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import com.shervin_hms_project.hms.enums.StaffAbsenceType;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.DoctorAwayEvent;
import com.shervin_hms_project.hms.notification.event.LeaveDecidedEvent;
import com.shervin_hms_project.hms.notification.event.LeaveRequestedEvent;
import com.shervin_hms_project.hms.notification.event.NurseAwayEvent;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseCoverRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.nursing.NurseCoverService;
import com.shervin_hms_project.hms.service.nursing.NurseDuty;
import com.shervin_hms_project.hms.service.nursing.NurseDutyService;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static org.springframework.http.HttpStatus.FORBIDDEN;

/**
 * Leave and emergency absences. Staff ask for leave, or a supervisor asks for a nurse, and whoever has the special action
 * of Staff Leave decides. An emergency absence counts at once, so a supervisor can find cover without waiting.
 */
@Service
@RequiredArgsConstructor
public class StaffAbsenceService {

    /** Patients come and go, so cover is only asked for the coming days. */
    private static final int COVER_DAYS = 14;
    private static final int MAX_DAYS = 366;
    private static final String MODULE = "STAFF_LEAVE";
    private static final DateTimeFormatter DAY = DateTimeFormatter.ofPattern("MMM d", Locale.ENGLISH);

    private final StaffAbsenceRepository absenceRepository;
    private final EmployeeRepository employeeRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseAssignmentRepository assignmentRepository;
    private final NurseCoverRepository coverRepository;
    private final AppointmentRepository appointmentRepository;
    private final NurseDutyService dutyService;
    private final NurseCoverService coverService;
    private final RbacPermissionEvaluator rbac;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    public enum Show {
        REQUESTED,
        CURRENT,
        PAST,
        CANCELLED
    }

    /** Supervisors see nurses only. CANCELLED also has what was declined. */
    @Transactional(readOnly = true)
    public List<StaffAbsenceResponse> getAbsences(Show show) {
        LocalDate today = today();
        List<StaffAbsence> absences = switch (show) {
            case REQUESTED -> absenceRepository.findWaiting(StaffAbsenceStatus.REQUESTED);
            case CURRENT -> absenceRepository.findEndingFrom(StaffAbsenceStatus.ACTIVE, today);
            case PAST -> absenceRepository.findEndedBefore(StaffAbsenceStatus.ACTIVE, today);
            case CANCELLED -> absenceRepository.findLatest(List.of(StaffAbsenceStatus.CANCELLED, StaffAbsenceStatus.DECLINED));
        };
        return absences.stream().map(this::toResponse).filter(absence -> maySee(absence.kind())).toList();
    }

    @Transactional
    public StaffAbsenceResponse create(SaveStaffAbsenceRequest request) {
        if ((request.nurseProfileId() == null) == (request.doctorProfileId() == null)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose the nurse or the doctor who is away");
        }
        Employee employee = request.nurseProfileId() != null
                ? nurseProfileRepository.findById(request.nurseProfileId()).filter(nurse -> Boolean.TRUE.equals(nurse.getActive()))
                        .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active nurse profile not found")).getEmployee()
                // Locking the doctor keeps a booking for these days from being saved at the same time.
                : doctorProfileRepository.findByIdForUpdate(request.doctorProfileId()).filter(doctor -> Boolean.TRUE.equals(doctor.getActive()))
                        .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found")).getEmployee();
        requireSee(kindOf(employee));
        employeeRepository.findByIdForUpdate(employee.getId());
        boolean counts = mayDecide() || request.type() == StaffAbsenceType.EMERGENCY;
        if (!mayDecide() && request.type() == StaffAbsenceType.EMERGENCY) {
            requireStartsNow(request.firstDay());
        }
        requireDays(request.firstDay(), request.lastDay(), employee, counts, null);
        return save(employee, request.type(), request.firstDay(), request.lastDay(), request.note(), counts);
    }

    /** The signed-in nurse or doctor asks for leave. */
    @Transactional
    public MyLeaveResponse requestMine(RequestLeaveRequest request) {
        Employee employee = me();
        employeeRepository.findByIdForUpdate(employee.getId());
        requireDays(request.firstDay(), request.lastDay(), employee, false, null);
        return toMine(absenceRepository.findById(save(employee, StaffAbsenceType.LEAVE, request.firstDay(), request.lastDay(),
                request.note(), false).id()).orElseThrow());
    }

    private StaffAbsenceResponse save(Employee employee, StaffAbsenceType type, LocalDate firstDay, LocalDate lastDay, String note, boolean counts) {
        StaffAbsence saved = absenceRepository.saveAndFlush(StaffAbsence.builder()
                .employee(employee).type(type).firstDay(firstDay).lastDay(lastDay).note(TextValues.trimToNull(note))
                .status(counts ? StaffAbsenceStatus.ACTIVE : StaffAbsenceStatus.REQUESTED).build());
        audit(counts ? "ADD_STAFF_ABSENCE" : "REQUEST_LEAVE", saved, Map.of());
        if (counts) {
            return afterChange(saved);
        }
        eventPublisher.publishEvent(new LeaveRequestedEvent(saved.getId(), PersonNames.of(employee), days(saved),
                userRepository.findActiveIdsAllowed(MODULE, "MANAGE"), currentUserService.requireUser().getId()));
        return toResponse(saved);
    }

    @Transactional(readOnly = true)
    public List<MyLeaveResponse> getMine() {
        return absenceRepository.findTop50ByEmployeeIdOrderByFirstDayDescIdDesc(me().getId()).stream().map(StaffAbsenceService::toMine).toList();
    }

    /** Approved leave may already have cover, so only the people who decide can cancel it. */
    @Transactional
    public MyLeaveResponse cancelMine(Long absenceId) {
        Long employeeId = me().getId();
        StaffAbsence absence = absenceRepository.findByIdForUpdate(absenceId).filter(row -> row.getEmployee().getId().equals(employeeId))
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Leave not found"));
        if (absence.getStatus() != StaffAbsenceStatus.REQUESTED) {
            throw new HmsDomainException(CONFLICT, "Only a request that is still waiting can be cancelled. Ask the administrator");
        }
        setStatus(absence, StaffAbsenceStatus.CANCELLED, "CANCEL_LEAVE_REQUEST");
        return toMine(absence);
    }

    @Transactional
    public StaffAbsenceResponse approve(Long absenceId) {
        StaffAbsence absence = findRequested(absenceId);
        lock(absence.getEmployee());
        requireDays(absence.getFirstDay(), absence.getLastDay(), absence.getEmployee(), true, absenceId);
        setStatus(absence, StaffAbsenceStatus.ACTIVE, "APPROVE_LEAVE");
        tellStaff(absence, true);
        return afterChange(absence);
    }

    @Transactional
    public StaffAbsenceResponse decline(Long absenceId, DeclineLeaveRequest request) {
        StaffAbsence absence = findRequested(absenceId);
        absence.setDeclineReason(request.reason().trim());
        setStatus(absence, StaffAbsenceStatus.DECLINED, "DECLINE_LEAVE");
        tellStaff(absence, false);
        return toResponse(absence);
    }

    private StaffAbsence findRequested(Long absenceId) {
        StaffAbsence absence = absenceRepository.findByIdForUpdate(absenceId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Leave not found"));
        if (absence.getStatus() != StaffAbsenceStatus.REQUESTED) {
            throw new HmsDomainException(CONFLICT, "This request was already answered or cancelled");
        }
        return absence;
    }

    private void setStatus(StaffAbsence absence, StaffAbsenceStatus status, String action) {
        Map<String, Object> oldValues = values(absence);
        absence.setStatus(status);
        absenceRepository.saveAndFlush(absence);
        audit(action, absence, oldValues);
    }

    private void tellStaff(StaffAbsence absence, boolean approved) {
        eventPublisher.publishEvent(new LeaveDecidedEvent(absence.getId(), days(absence), approved,
                userRepository.findByEmployeeIdAndIsActiveTrue(absence.getEmployee().getId()).map(User::getId).orElse(null),
                currentUserService.requireUser().getId()));
    }

    /** Locking the doctor keeps a booking for these days from being saved at the same time. */
    private void lock(Employee employee) {
        doctorProfileRepository.findByEmployeeId(employee.getId()).ifPresent(doctor -> doctorProfileRepository.findByIdForUpdate(doctor.getId()));
        employeeRepository.findByIdForUpdate(employee.getId());
    }

    private Employee me() {
        Employee employee = currentUserService.requireUser().getEmployee();
        if (employee == null || (!nurseProfileRepository.existsByEmployeeId(employee.getId())
                && !doctorProfileRepository.existsByEmployeeId(employee.getId()))) {
            throw new HmsDomainException(FORBIDDEN, "Only nurses and doctors ask for leave here");
        }
        return employee;
    }

    @Transactional
    public StaffAbsenceResponse update(Long absenceId, SaveStaffAbsenceRequest request) {
        StaffAbsence absence = findChangeable(absenceId);
        Employee employee = absence.getEmployee();
        if (!mayDecide() && request.type() != absence.getType()) {
            throw new HmsDomainException(FORBIDDEN, "Only the administrator can change the type of an absence");
        }
        lock(employee);
        boolean counts = absence.getStatus() == StaffAbsenceStatus.ACTIVE;
        requireDays(request.firstDay(), request.lastDay(), employee, counts, absenceId);
        if (!mayDecide() && absence.getType() == StaffAbsenceType.EMERGENCY && !request.firstDay().equals(absence.getFirstDay())) {
            requireStartsNow(request.firstDay());
        }

        Map<String, Object> oldValues = values(absence);
        absence.setType(request.type());
        absence.setFirstDay(request.firstDay());
        absence.setLastDay(request.lastDay());
        absence.setNote(TextValues.trimToNull(request.note()));
        absenceRepository.saveAndFlush(absence);
        audit("UPDATE_STAFF_ABSENCE", absence, oldValues);
        if (!counts) {
            return toResponse(absence);
        }
        coverService.endNotNeededBy(absence);
        return afterChange(absence);
    }

    @Transactional
    public StaffAbsenceResponse cancel(Long absenceId) {
        StaffAbsence absence = findChangeable(absenceId);
        setStatus(absence, StaffAbsenceStatus.CANCELLED, "CANCEL_STAFF_ABSENCE");
        coverService.endNotNeededBy(absence);
        return toResponse(absence);
    }

    /** The front desk is told about appointments to move, and supervisors about patients who need another nurse. */
    private StaffAbsenceResponse afterChange(StaffAbsence absence) {
        StaffAbsenceResponse response = toResponse(absence);
        if (response.toMove() > 0) {
            eventPublisher.publishEvent(new DoctorAwayEvent(absence.getId(), response.name(), response.toMove(),
                    currentUserService.requireUser().getId()));
        }
        if (response.withoutCover() > 0) {
            eventPublisher.publishEvent(new NurseAwayEvent(absence.getId(), response.name(), days(absence), response.withoutCover(),
                    currentUserService.requireUser().getId()));
        }
        return response;
    }

    private static void requireStartsNow(LocalDate firstDay) {
        if (firstDay.isAfter(today().plusDays(1))) {
            throw new HmsDomainException(BAD_REQUEST, "An emergency absence starts today or tomorrow. Ask for leave for later days");
        }
    }

    /** An absence that counts may overlap a request that is still waiting. The request then cannot be approved as it is. */
    private void requireDays(LocalDate firstDay, LocalDate lastDay, Employee employee, boolean counts, Long absenceId) {
        if (lastDay.isBefore(firstDay)) {
            throw new HmsDomainException(BAD_REQUEST, "The last day cannot be before the first day");
        }
        if (lastDay.isBefore(today())) {
            throw new HmsDomainException(BAD_REQUEST, "The last day is already over");
        }
        if (firstDay.plusDays(MAX_DAYS).isBefore(lastDay)) {
            throw new HmsDomainException(BAD_REQUEST, "Leave can be at most one year. Check the dates");
        }
        List<StaffAbsenceStatus> taken = counts ? List.of(StaffAbsenceStatus.ACTIVE)
                : List.of(StaffAbsenceStatus.ACTIVE, StaffAbsenceStatus.REQUESTED);
        absenceRepository.findOverlapping(employee.getId(), taken, firstDay, lastDay).stream()
                .filter(other -> !other.getId().equals(absenceId)).findFirst().ifPresent(other -> {
                    throw new HmsDomainException(CONFLICT, PersonNames.of(employee) + (other.getStatus() == StaffAbsenceStatus.ACTIVE
                            ? " is already away on some of these days" : " already asked for leave on some of these days"));
                });
    }

    /** Every shift the nurse would have had a patient in, for the coming two weeks, with who has the patient now. */
    @Transactional(readOnly = true)
    public List<CoverNeed> getCoverNeeds(Long absenceId) {
        StaffAbsence absence = absenceRepository.findById(absenceId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Leave not found"));
        if (absence.getStatus() != StaffAbsenceStatus.ACTIVE) {
            throw new HmsDomainException(CONFLICT, "Cover is chosen after the leave is approved");
        }
        return nurseProfileRepository.findByEmployeeId(absence.getEmployee().getId())
                .map(nurse -> coverNeeds(absence, nurse)).orElse(List.of());
    }

    private List<CoverNeed> coverNeeds(StaffAbsence absence, NurseProfile nurse) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = today();
        LocalDate first = absence.getFirstDay().isBefore(today) ? today : absence.getFirstDay();
        LocalDate last = absence.getLastDay().isAfter(today.plusDays(COVER_DAYS - 1)) ? today.plusDays(COVER_DAYS - 1) : absence.getLastDay();
        if (last.isBefore(first)) {
            return List.of();
        }
        List<NurseAssignment> assignments = assignmentRepository.findByNurseProfileIdAndActiveTrue(nurse.getId());
        List<NurseCover> promised = Stream.concat(
                        coverRepository.findByActiveTrueAndNurseProfileIdAndDateBetween(nurse.getId(), first, last).stream(),
                        coverRepository.findByActiveTrueAndAbsenceIdAndDateGreaterThanEqual(absence.getId(), first).stream())
                .distinct().toList();
        NurseDuty duty = dutyService.load(Stream.concat(assignments.stream().map(NurseAssignment::getAdmission),
                promised.stream().map(NurseCover::getAdmission)).map(Admission::getId).collect(Collectors.toSet()), first, last);

        record Key(Long admissionId, Long assignmentId, LocalDate date, String shift) {
        }
        Map<Key, CoverNeed> needs = new LinkedHashMap<>();
        first.datesUntil(last.plusDays(1)).forEach(date -> NursingSchedule.SHIFTS.stream()
                .filter(shift -> NursingSchedule.shiftEnd(date, shift).isAfter(now)).forEach(shift -> {
                    assignments.stream()
                            .filter(assignment -> NurseDuty.isFor(assignment, date, shift) && duty.calendar().isScheduled(nurse, date, shift)
                                    && duty.calendar().isInWard(nurse, date, assignment.getAdmission().getWard()))
                            .forEach(assignment -> needs.putIfAbsent(
                                    new Key(assignment.getAdmission().getId(), assignment.getId(), date, shift),
                                    need(assignment.getAdmission(), assignment.getId(), date, shift, duty)));
                    promised.stream().filter(cover -> cover.getDate().equals(date) && cover.getShift().equals(shift)).forEach(cover -> {
                        Long assignmentId = cover.getAssignment() == null ? null : cover.getAssignment().getId();
                        needs.putIfAbsent(new Key(cover.getAdmission().getId(), assignmentId, date, shift),
                                need(cover.getAdmission(), assignmentId, date, shift, duty));
                    });
                }));
        return List.copyOf(needs.values());
    }

    private static CoverNeed need(Admission admission, Long assignmentId, LocalDate date, String shift, NurseDuty duty) {
        List<NurseDuty.OnDuty> onDuty = duty.on(admission.getId(), date, shift);
        Optional<NurseDuty.OnDuty> cover = onDuty.stream().filter(nurse -> nurse.cover() != null
                && Objects.equals(nurse.assignment() == null ? null : nurse.assignment().getId(), assignmentId)).findFirst();
        Optional<NurseDuty.OnDuty> has = cover.or(() -> onDuty.stream().findFirst());
        return new CoverNeed(admission.getId(), PersonNames.of(admission.getPatient()), BedLocation.of(admission.getBed()),
                assignmentId, date, shift, cover.map(nurse -> nurse.cover().getId()).orElse(null),
                has.map(nurse -> nurse.nurse().getId()).orElse(null),
                has.map(nurse -> PersonNames.of(nurse.nurse().getEmployee())).orElse(null));
    }

    /** Which days booking has to skip, without saying why. */
    @Transactional(readOnly = true)
    public List<DoctorAbsence> getDoctorAbsences() {
        List<StaffAbsence> absences = absenceRepository.findEndingFrom(StaffAbsenceStatus.ACTIVE, LocalDate.now());
        Map<Long, Long> doctors = doctorProfileRepository.findByEmployeeIdIn(
                        absences.stream().map(absence -> absence.getEmployee().getId()).toList()).stream()
                .collect(Collectors.toMap(doctor -> doctor.getEmployee().getId(), DoctorProfile::getId));
        return absences.stream().filter(absence -> doctors.containsKey(absence.getEmployee().getId()))
                .map(absence -> new DoctorAbsence(doctors.get(absence.getEmployee().getId()), absence.getFirstDay(), absence.getLastDay()))
                .toList();
    }

    private StaffAbsence findChangeable(Long absenceId) {
        StaffAbsence absence = absenceRepository.findByIdForUpdate(absenceId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Leave not found"));
        StaffAbsenceResponse.Kind kind = kindOf(absence.getEmployee());
        requireSee(kind);
        if (absence.getStatus() != StaffAbsenceStatus.ACTIVE && absence.getStatus() != StaffAbsenceStatus.REQUESTED) {
            throw new HmsDomainException(CONFLICT, "This leave is already cancelled or declined");
        }
        if (!mayChange(absence, kind)) {
            throw new HmsDomainException(FORBIDDEN, "This leave is approved. Only the administrator can change it");
        }
        return absence;
    }

    /** Without the right to decide, only what did not need a decision can be changed. */
    private boolean mayChange(StaffAbsence absence, StaffAbsenceResponse.Kind kind) {
        return switch (absence.getStatus()) {
            case REQUESTED -> maySee(kind);
            case ACTIVE -> mayDecide() || (maySee(kind) && absence.getType() == StaffAbsenceType.EMERGENCY);
            case DECLINED, CANCELLED -> false;
        };
    }

    private StaffAbsenceResponse.Kind kindOf(Employee employee) {
        return doctorProfileRepository.existsByEmployeeId(employee.getId()) ? StaffAbsenceResponse.Kind.DOCTOR : StaffAbsenceResponse.Kind.NURSE;
    }

    private boolean mayDecide() {
        return rbac.can(MODULE, "MANAGE");
    }

    private boolean maySee(StaffAbsenceResponse.Kind kind) {
        return mayDecide() || (kind == StaffAbsenceResponse.Kind.NURSE && rbac.can(MODULE, "WRITE"));
    }

    private void requireSee(StaffAbsenceResponse.Kind kind) {
        if (!maySee(kind)) {
            throw new HmsDomainException(FORBIDDEN, "You cannot record leave for " + (kind == StaffAbsenceResponse.Kind.DOCTOR ? "doctors" : "nurses"));
        }
    }

    private static MyLeaveResponse toMine(StaffAbsence absence) {
        return new MyLeaveResponse(absence.getId(), absence.getType(), absence.getFirstDay(), absence.getLastDay(), absence.getNote(),
                absence.getStatus(), absence.getDeclineReason());
    }

    private static String days(StaffAbsence absence) {
        String first = absence.getFirstDay().format(DAY);
        return absence.getFirstDay().equals(absence.getLastDay()) ? first : first + " to " + absence.getLastDay().format(DAY);
    }

    private StaffAbsenceResponse toResponse(StaffAbsence absence) {
        Employee employee = absence.getEmployee();
        Optional<DoctorProfile> doctor = doctorProfileRepository.findByEmployeeId(employee.getId());
        Optional<NurseProfile> nurse = doctor.isPresent() ? Optional.empty() : nurseProfileRepository.findByEmployeeId(employee.getId());
        LocalDate today = today();
        boolean requested = absence.getStatus() == StaffAbsenceStatus.REQUESTED;
        boolean current = (requested || absence.getStatus() == StaffAbsenceStatus.ACTIVE) && !absence.getLastDay().isBefore(today);
        int withoutCover = !current ? 0 : nurse.map(profile -> (int) coverNeeds(absence, profile).stream()
                .filter(need -> requested || need.nurse() == null).count()).orElse(0);
        int toMove = !current ? 0 : doctor.map(profile -> (int) appointmentRepository.countByDoctorProfileIdAndDateBetweenAndStatusIn(
                profile.getId(), absence.getFirstDay().isBefore(LocalDate.now()) ? LocalDate.now() : absence.getFirstDay(),
                absence.getLastDay(), AppointmentStatus.WAITING)).orElse(0);
        StaffAbsenceResponse.Kind kind = doctor.isPresent() ? StaffAbsenceResponse.Kind.DOCTOR : StaffAbsenceResponse.Kind.NURSE;
        return new StaffAbsenceResponse(absence.getId(), kind,
                nurse.map(NurseProfile::getId).orElse(null), doctor.map(DoctorProfile::getId).orElse(null), PersonNames.of(employee),
                employee.getDepartment() == null ? null : employee.getDepartment().getName(), absence.getType(),
                absence.getFirstDay(), absence.getLastDay(), absence.getNote(), absence.getStatus(), absence.getDeclineReason(),
                withoutCover, toMove, mayChange(absence, kind));
    }

    private static LocalDate today() {
        return NursingSchedule.shiftDay(LocalDateTime.now());
    }

    private static Map<String, Object> values(StaffAbsence absence) {
        return Map.of("type", absence.getType().name(), "firstDay", absence.getFirstDay().toString(),
                "lastDay", absence.getLastDay().toString(), "status", absence.getStatus().name());
    }

    private void audit(String action, StaffAbsence absence, Map<String, Object> oldValues) {
        auditService.log(AuditLogRequest.builder().module(MODULE).action(action).entityType("STAFF_ABSENCE")
                .entityId(absence.getId()).description(action + " for " + PersonNames.of(absence.getEmployee()))
                .oldValues(oldValues).newValues(values(absence)).build());
    }
}
