package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentCount;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentFilter;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentResponse;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentRescheduleResponse;
import com.shervin_hms_project.hms.dto.scheduling.RescheduleAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.AvailableSlotResponse;
import com.shervin_hms_project.hms.dto.scheduling.BookAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.EditAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.GuestBookingRequest;
import com.shervin_hms_project.hms.dto.scheduling.UpdateAppointmentStatusRequest;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.AppointmentNumberSequence;
import com.shervin_hms_project.hms.entity.AppointmentReschedule;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.PhysicianSchedule;
import com.shervin_hms_project.hms.entity.StaffAbsence;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.AppointmentType;
import com.shervin_hms_project.hms.enums.CancellationReason;
import com.shervin_hms_project.hms.enums.RescheduleReason;
import com.shervin_hms_project.hms.enums.StaffAbsenceStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.AppointmentBookedEvent;
import com.shervin_hms_project.hms.notification.event.AppointmentRescheduledEvent;
import com.shervin_hms_project.hms.repository.AppointmentNumberSequenceRepository;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.AppointmentRescheduleRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.repository.PhysicianScheduleRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import jakarta.persistence.criteria.CriteriaBuilder;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.dao.DataIntegrityViolationException;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.EnumSet;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.TreeMap;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class AppointmentServiceImpl implements AppointmentService {

    static final Set<AppointmentStatus> NON_BLOCKING_STATUSES =
            EnumSet.of(AppointmentStatus.CANCELLED);

    /** Appointments that can be moved. A patient who did not come may get a new time. */
    private static final Set<AppointmentStatus> MOVABLE_STATUSES = EnumSet.of(AppointmentStatus.PENDING,
            AppointmentStatus.CONFIRMED, AppointmentStatus.RESCHEDULED, AppointmentStatus.NO_SHOW);

    private static final int MAX_PAGE_SIZE = 200;
    private static final int MAX_COUNTED_DAYS = 100;

    /** What each status can change to. Statuses that are not listed are final. */
    private static final Map<AppointmentStatus, Set<AppointmentStatus>> NEXT_STATUSES = Map.of(
            AppointmentStatus.PENDING, EnumSet.of(
                    AppointmentStatus.CONFIRMED, AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW),
            AppointmentStatus.CONFIRMED, EnumSet.of(
                    AppointmentStatus.CHECKED_IN, AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW),
            AppointmentStatus.RESCHEDULED, EnumSet.of(AppointmentStatus.CONFIRMED,
                    AppointmentStatus.CHECKED_IN, AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW),
            AppointmentStatus.CHECKED_IN, EnumSet.of(AppointmentStatus.COMPLETED));

    private final AppointmentRepository appointmentRepository;
    private final AppointmentRescheduleRepository rescheduleRepository;
    private final AppointmentNumberSequenceRepository sequenceRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final PatientRepository patientRepository;
    private final PhysicianScheduleRepository physicianScheduleRepository;
    private final UserRepository userRepository;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;
    private final StaffAbsenceRepository staffAbsenceRepository;

    @Override
    @Transactional
    public AppointmentResponse bookAppointment(BookAppointmentRequest request) {
        if (request.type() == null || request.source() == null) {
            throw new HmsDomainException(BAD_REQUEST, "type and source are required");
        }

        Patient patient = patientRepository.findById(request.patientId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Patient not found"));
        DoctorProfile doctor = lockActiveDoctor(request.doctorProfileId());
        int duration = requireFreeSlot(doctor, request.date(), request.time());

        AppointmentStatus initialStatus = request.source() == AppointmentSource.FRONT_DESK
                ? AppointmentStatus.CONFIRMED
                : AppointmentStatus.PENDING;
        return toResponse(save(Appointment.builder()
                .patient(patient)
                .doctorProfile(doctor)
                .date(request.date())
                .time(request.time())
                .durationMinutes(duration)
                .type(request.type())
                .reason(trimToNull(request.reason()))
                .status(initialStatus)
                .source(request.source())
                .build(), currentUserService.requireUser().getId()));
    }

    @Override
    @Transactional
    public Appointment bookGuest(DoctorProfile doctor, GuestBookingRequest request, int durationMinutes) {
        return save(Appointment.builder()
                .guestFirstName(request.firstName().trim())
                .guestMiddleName(trimToNull(request.middleName()))
                .guestLastName(request.lastName().trim())
                .guestBirthDate(request.dateOfBirth())
                .guestSex(request.sex())
                .guestPhone(request.phone().trim())
                .guestEmail(request.email().trim())
                .guestAddress(trimToNull(request.address()))
                .guestBloodType(request.bloodType())
                .guestVisitedBefore(request.visitedBefore())
                .guestPatientIdProvided(trimToNull(request.patientIdProvided()))
                .doctorProfile(doctor)
                .date(request.date())
                .time(request.time())
                .durationMinutes(durationMinutes)
                .type(AppointmentType.CONSULTATION)
                .reason(trimToNull(request.reason()))
                .additionalNotes(trimToNull(request.additionalNotes()))
                .status(AppointmentStatus.PENDING)
                .source(AppointmentSource.ONLINE)
                .build(), null);
    }

    /** Numbers and stores the appointment, then tells the doctor. bookedBy is null when a guest booked. */
    private Appointment save(Appointment appointment, Long bookedBy) {
        DoctorProfile doctor = appointment.getDoctorProfile();
        String appointmentNo = nextAppointmentNo(appointment.getDate());
        appointment.setAppointmentNo(appointmentNo);
        Appointment saved;
        try {
            saved = appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new HmsDomainException(CONFLICT, "Slot is already booked");
        }

        auditService.log(AuditLogRequest.builder()
                .module("APPOINTMENTS")
                .action("BOOK_APPOINTMENT")
                .entityType("APPOINTMENT")
                .entityId(saved.getId())
                .description("Booked appointment " + appointmentNo)
                .newValues(Map.of(
                        "appointmentNo", appointmentNo,
                        "doctorProfileId", doctor.getId(),
                        "date", saved.getDate().toString(),
                        "time", saved.getTime().toString(),
                        "status", saved.getStatus().name(),
                        "identityType", saved.getPatient() == null ? "GUEST" : "PATIENT"))
                .build());

        eventPublisher.publishEvent(new AppointmentBookedEvent(saved.getId(), appointmentNo, saved.getDate(), saved.getTime(),
                userIdOf(doctor), bookedBy, saved.getPatient() == null));
        return saved;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AvailableSlotResponse> getAvailableSlots(Long doctorProfileId, LocalDate date) {
        DoctorProfile doctor = activeDoctorProfile(doctorProfileId);
        List<PhysicianSchedule> schedules = activeSchedules(doctor.getId(), date);
        if (schedules.isEmpty() || isAway(doctor, date)) {
            return List.of();
        }

        List<Appointment> booked = appointmentRepository.findByDoctorProfileIdAndDateAndStatusNotIn(
                doctor.getId(), date, NON_BLOCKING_STATUSES);
        return openTimes(schedules, date).entrySet().stream()
                .filter(slot -> !overlapsAny(booked, slot.getKey(), slot.getValue()))
                .map(slot -> new AvailableSlotResponse(slot.getKey()))
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AppointmentResponse> search(AppointmentFilter filter, boolean ascending, int page, int size) {
        Specification<Appointment> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (filter.date() != null) {
                all.add(cb.equal(root.get("date"), filter.date()));
            }
            if (filter.from() != null) {
                all.add(cb.greaterThanOrEqualTo(root.get("date"), filter.from()));
            }
            if (filter.to() != null) {
                all.add(cb.lessThanOrEqualTo(root.get("date"), filter.to()));
            }
            if (filter.status() != null && !filter.status().isEmpty()) {
                all.add(root.get("status").in(filter.status()));
            }
            if (filter.doctorId() != null) {
                all.add(cb.equal(root.get("doctorProfile").get("id"), filter.doctorId()));
            }
            if (filter.patientId() != null) {
                all.add(cb.equal(root.get("patient").get("id"), filter.patientId()));
            }
            if (trimToNull(filter.department()) != null) {
                all.add(cb.equal(root.get("doctorProfile").get("employee").get("department").get("name"),
                        filter.department().trim()));
            }
            if (filter.source() != null) {
                all.add(cb.equal(root.get("source"), filter.source()));
            }
            if (Boolean.TRUE.equals(filter.unlinked())) {
                all.add(cb.isNull(root.get("patient")));
            }
            if (Boolean.TRUE.equals(filter.toMove())) {
                Subquery<Long> away = query.subquery(Long.class);
                Root<StaffAbsence> absence = away.from(StaffAbsence.class);
                away.select(absence.get("id")).where(
                        cb.equal(absence.get("employee"), root.get("doctorProfile").get("employee")),
                        cb.equal(absence.get("status"), StaffAbsenceStatus.ACTIVE),
                        cb.lessThanOrEqualTo(absence.get("firstDay"), root.<LocalDate>get("date")),
                        cb.greaterThanOrEqualTo(absence.get("lastDay"), root.<LocalDate>get("date")));
                all.add(cb.greaterThanOrEqualTo(root.get("date"), LocalDate.now()));
                all.add(root.get("status").in(AppointmentStatus.WAITING));
                all.add(cb.exists(away));
            }
            if (trimToNull(filter.q()) != null) {
                all.add(matches(root, cb, filter.q().trim()));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        Sort order = Sort.by(ascending ? Sort.Order.asc("date") : Sort.Order.desc("date"),
                Sort.Order.asc("time"), Sort.Order.asc("id"));
        Page<Appointment> found = appointmentRepository.findAll(matching,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), order));
        List<StaffAbsence> absences = found.isEmpty() ? List.of() : staffAbsenceRepository.findActiveBetween(
                found.stream().map(Appointment::getDate).min(Comparator.naturalOrder()).orElseThrow(),
                found.stream().map(Appointment::getDate).max(Comparator.naturalOrder()).orElseThrow());
        return PageResponse.of(found, appointment -> toResponse(appointment, absences));
    }

    /** The left join keeps guests, who have no patient record. */
    private static Predicate matches(Root<Appointment> root, CriteriaBuilder cb, String text) {
        String pattern = "%" + text.toLowerCase() + "%";
        Join<Appointment, Patient> patient = root.join("patient", JoinType.LEFT);
        return cb.or(Stream.of(
                        root.<String>get("appointmentNo"), patient.<String>get("patientNo"),
                        patient.<String>get("phone"), root.<String>get("guestPhone"),
                        name(cb, patient.get("firstName"), patient.get("lastName")),
                        name(cb, patient.get("lastName"), patient.get("firstName")),
                        name(cb, root.get("guestFirstName"), root.get("guestLastName")),
                        name(cb, root.get("guestLastName"), root.get("guestFirstName")))
                .map(value -> cb.like(cb.lower(value), pattern))
                .toArray(Predicate[]::new));
    }

    private static Expression<String> name(CriteriaBuilder cb, Expression<String> one, Expression<String> other) {
        return cb.concat(cb.concat(one, " "), other);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentCount> countByDay(LocalDate from, LocalDate to, Long doctorProfileId, String department) {
        if (to.isBefore(from) || from.plusDays(MAX_COUNTED_DAYS).isBefore(to)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a period of at most " + MAX_COUNTED_DAYS + " days");
        }
        return appointmentRepository.countByDay(from, to, doctorProfileId, trimToNull(department));
    }

    @Override
    @Transactional(readOnly = true)
    public AppointmentResponse get(Long appointmentId) {
        return toResponse(appointmentRepository.findById(appointmentId).orElseThrow(this::notFound));
    }

    @Override
    @Transactional
    public AppointmentResponse changeStatus(Long appointmentId, UpdateAppointmentStatusRequest request) {
        AppointmentStatus status = request.status();
        String note = trimToNull(request.cancellationNote());
        requireCancellationReason(status, request.cancellationReason(), note);
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElseThrow(this::notFound);
        AppointmentStatus current = appointment.getStatus();
        if (!NEXT_STATUSES.getOrDefault(current, Set.of()).contains(status)) {
            throw new HmsDomainException(CONFLICT, "An appointment cannot change from " + current + " to " + status);
        }
        if (status == AppointmentStatus.CHECKED_IN && !appointment.getDate().equals(LocalDate.now())) {
            throw new HmsDomainException(CONFLICT, "Patients can only be checked in on the day of the appointment");
        }
        if (status == AppointmentStatus.NO_SHOW
                && appointment.getDate().atTime(appointment.getTime()).isAfter(LocalDateTime.now())) {
            throw new HmsDomainException(CONFLICT, "An appointment can only be marked as a no-show after its start time");
        }
        appointment.setStatus(status);
        Map<String, Object> newValues = new LinkedHashMap<>();
        newValues.put("status", status.name());
        if (status == AppointmentStatus.CANCELLED) {
            appointment.setCancellationReason(request.cancellationReason());
            appointment.setCancellationNote(note);
            appointment.setCancelledAt(LocalDateTime.now());
            appointment.setCancelledBy(currentUserService.requireUser());
            newValues.put("cancellationReason", request.cancellationReason().name());
            if (note != null) {
                newValues.put("cancellationNote", note);
            }
        }
        auditService.log(AuditLogRequest.builder()
                .module("APPOINTMENTS")
                .action("CHANGE_APPOINTMENT_STATUS")
                .entityType("APPOINTMENT")
                .entityId(appointment.getId())
                .description("Changed appointment " + appointment.getAppointmentNo() + " to " + status)
                .oldValues(Map.of("status", current.name()))
                .newValues(newValues)
                .build());
        return toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse completeOwnVisit(Long appointmentId) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElseThrow(this::notFound);
        Employee employee = currentUserService.requireUser().getEmployee();
        if (employee == null || !employee.getId().equals(appointment.getDoctorProfile().getEmployee().getId())) {
            throw new HmsDomainException(FORBIDDEN, "Doctors can only complete their own visits");
        }
        return changeStatus(appointmentId, new UpdateAppointmentStatusRequest(AppointmentStatus.COMPLETED, null, null));
    }

    @Override
    @Transactional
    public AppointmentResponse edit(Long appointmentId, EditAppointmentRequest request) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElseThrow(this::notFound);
        if (!AppointmentStatus.WAITING.contains(appointment.getStatus())) {
            throw new HmsDomainException(CONFLICT,
                    "An appointment that is " + appointment.getStatus() + " cannot be edited");
        }
        String reason = trimToNull(request.reason());
        String notes = trimToNull(request.additionalNotes());
        if (reason == null && appointment.getSource() == AppointmentSource.FRONT_DESK) {
            throw new HmsDomainException(BAD_REQUEST, "Enter the reason for the visit");
        }
        // The audit record names what changed. It does not repeat what the patient told the hospital.
        List<String> changed = new ArrayList<>();
        if (appointment.getType() != request.type()) {
            changed.add("type");
        }
        if (!Objects.equals(appointment.getReason(), reason)) {
            changed.add("reason");
        }
        if (!Objects.equals(appointment.getAdditionalNotes(), notes)) {
            changed.add("additionalNotes");
        }
        if (changed.isEmpty()) {
            return toResponse(appointment);
        }
        AppointmentType previousType = appointment.getType();
        appointment.setType(request.type());
        appointment.setReason(reason);
        appointment.setAdditionalNotes(notes);
        auditService.log(AuditLogRequest.builder()
                .module("APPOINTMENTS")
                .action("EDIT_APPOINTMENT")
                .entityType("APPOINTMENT")
                .entityId(appointment.getId())
                .description("Edited appointment " + appointment.getAppointmentNo())
                .oldValues(Map.of("type", previousType.name()))
                .newValues(Map.of("type", request.type().name(), "changed", changed))
                .build());
        return toResponse(appointment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentResponse> findSameDay(LocalDate date, Long patientId, Long appointmentId) {
        if ((patientId == null) == (appointmentId == null)) {
            throw new HmsDomainException(BAD_REQUEST, "Name either the patient or the appointment");
        }
        Appointment current = appointmentId == null ? null
                : appointmentRepository.findById(appointmentId).orElseThrow(this::notFound);
        Patient patient = current != null ? current.getPatient() : patientRepository.findById(patientId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Patient not found"));
        List<Appointment> found = patient != null
                ? sameDay(date, patient.getId(), patient.getFirstName(), patient.getLastName(), patient.getDateOfBirth(), current)
                : sameDay(date, null, current.getGuestFirstName(), current.getGuestLastName(), current.getGuestBirthDate(), current);
        return found.stream().map(this::toResponse).toList();
    }

    private List<Appointment> sameDay(LocalDate date, Long patientId, String firstName, String lastName,
                                      LocalDate birthDate, Appointment current) {
        return appointmentRepository.findSameDay(date, patientId, firstName, lastName, birthDate,
                current == null ? -1L : current.getId(),
                EnumSet.of(AppointmentStatus.CANCELLED, AppointmentStatus.NO_SHOW));
    }

    @Override
    @Transactional
    public AppointmentResponse linkPatient(Long appointmentId, Long patientId) {
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElseThrow(this::notFound);
        if (appointment.getPatient() != null) {
            throw new HmsDomainException(CONFLICT, "This appointment already belongs to a patient record");
        }
        Patient patient = patientRepository.findById(patientId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Patient not found"));
        appointment.setPatient(patient);
        auditService.log(AuditLogRequest.builder()
                .module("APPOINTMENTS")
                .action("LINK_PATIENT")
                .entityType("APPOINTMENT")
                .entityId(appointment.getId())
                .description("Linked appointment " + appointment.getAppointmentNo() + " to patient " + patient.getPatientNo())
                .newValues(Map.of("patientId", patient.getId(), "patientNo", patient.getPatientNo()))
                .build());
        return toResponse(appointment);
    }

    @Override
    @Transactional
    public AppointmentResponse reschedule(Long appointmentId, RescheduleAppointmentRequest request) {
        String note = trimToNull(request.note());
        if (request.reason() == RescheduleReason.OTHER && note == null) {
            throw new HmsDomainException(BAD_REQUEST, "Describe the reason for rescheduling");
        }
        Appointment appointment = appointmentRepository.findByIdForUpdate(appointmentId).orElseThrow(this::notFound);
        AppointmentStatus current = appointment.getStatus();
        if (!MOVABLE_STATUSES.contains(current)) {
            throw new HmsDomainException(CONFLICT, "An appointment that is " + current + " cannot be rescheduled");
        }
        DoctorProfile previousDoctor = appointment.getDoctorProfile();
        LocalDateTime previousVisit = appointment.getDate().atTime(appointment.getTime());
        LocalDateTime newVisit = request.date().atTime(request.time());
        boolean doctorChanged = !previousDoctor.getId().equals(request.doctorProfileId());
        if (!doctorChanged && previousVisit.equals(newVisit)) {
            throw new HmsDomainException(BAD_REQUEST, "The appointment is already at this time");
        }
        DoctorProfile doctor = lockActiveDoctor(request.doctorProfileId());
        if (doctorChanged && !sameDepartment(previousDoctor, doctor)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a doctor of the same department");
        }
        int duration = requireFreeSlot(doctor, request.date(), request.time());

        User user = currentUserService.requireUser();
        appointment.setDoctorProfile(doctor);
        appointment.setDate(request.date());
        appointment.setTime(request.time());
        appointment.setDurationMinutes(duration);
        // Staff chose this free time themselves, so it needs no second confirmation.
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        appointment.setRescheduleCount(appointment.getRescheduleCount() + 1);
        try {
            appointmentRepository.saveAndFlush(appointment);
        } catch (DataIntegrityViolationException ex) {
            throw new HmsDomainException(CONFLICT, "Slot is already booked");
        }
        rescheduleRepository.save(AppointmentReschedule.builder()
                .appointment(appointment)
                .previousDoctorProfile(previousDoctor)
                .previousDate(previousVisit.toLocalDate())
                .previousTime(previousVisit.toLocalTime())
                .newDoctorProfile(doctor)
                .newDate(request.date())
                .newTime(request.time())
                .reason(request.reason())
                .note(note)
                .rescheduledBy(user)
                .build());

        Map<String, Object> newValues = new LinkedHashMap<>(visitValues(doctor, newVisit, AppointmentStatus.CONFIRMED));
        newValues.put("reason", request.reason().name());
        if (note != null) {
            newValues.put("note", note);
        }
        auditService.log(AuditLogRequest.builder()
                .module("APPOINTMENTS")
                .action("RESCHEDULE_APPOINTMENT")
                .entityType("APPOINTMENT")
                .entityId(appointment.getId())
                .description("Rescheduled appointment " + appointment.getAppointmentNo())
                .oldValues(visitValues(previousDoctor, previousVisit, current))
                .newValues(newValues)
                .build());
        eventPublisher.publishEvent(new AppointmentRescheduledEvent(appointment.getId(), appointment.getAppointmentNo(),
                previousVisit, newVisit, doctorChanged, userIdOf(previousDoctor), userIdOf(doctor), user.getId()));
        return toResponse(appointment);
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppointmentRescheduleResponse> getReschedules(Long appointmentId) {
        if (!appointmentRepository.existsById(appointmentId)) {
            throw notFound();
        }
        return rescheduleRepository.findByAppointmentIdOrderByIdDesc(appointmentId).stream()
                .map(move -> new AppointmentRescheduleResponse(move.getId(),
                        PersonNames.of(move.getPreviousDoctorProfile().getEmployee()), move.getPreviousDate(), move.getPreviousTime(),
                        PersonNames.of(move.getNewDoctorProfile().getEmployee()), move.getNewDate(), move.getNewTime(),
                        move.getReason(), move.getNote(), PersonNames.of(move.getRescheduledBy()), move.getCreatedAt()))
                .toList();
    }

    private static Map<String, Object> visitValues(DoctorProfile doctor, LocalDateTime visit, AppointmentStatus status) {
        return Map.of("doctorProfileId", doctor.getId(), "date", visit.toLocalDate().toString(),
                "time", visit.toLocalTime().toString(), "status", status.name());
    }

    private static boolean sameDepartment(DoctorProfile one, DoctorProfile other) {
        Department department = one.getEmployee().getDepartment();
        Department otherDepartment = other.getEmployee().getDepartment();
        return department != null && otherDepartment != null && department.getId().equals(otherDepartment.getId());
    }

    private Long userIdOf(DoctorProfile doctor) {
        return userRepository.findByEmployeeIdAndIsActiveTrue(doctor.getEmployee().getId()).map(User::getId).orElse(null);
    }

    private static void requireCancellationReason(AppointmentStatus status, CancellationReason reason, String note) {
        if (status != AppointmentStatus.CANCELLED) {
            if (reason != null || note != null) {
                throw new HmsDomainException(BAD_REQUEST, "A cancellation reason is only for a cancelled appointment");
            }
        } else if (reason == null) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a reason for cancelling");
        } else if (reason == CancellationReason.OTHER && note == null) {
            throw new HmsDomainException(BAD_REQUEST, "Describe the reason for cancelling");
        }
    }

    private HmsDomainException notFound() {
        return new HmsDomainException(NOT_FOUND, "Appointment not found");
    }

    private DoctorProfile activeDoctorProfile(Long doctorProfileId) {
        return doctorProfileRepository.findById(doctorProfileId)
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found"));
    }

    private DoctorProfile lockActiveDoctor(Long doctorProfileId) {
        return doctorProfileRepository.findByIdForUpdate(doctorProfileId)
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found"));
    }

    /** Returns the length of the slot. The doctor must be locked, so the slot stays free until the change is saved. */
    private int requireFreeSlot(DoctorProfile doctor, LocalDate date, LocalTime time) {
        List<PhysicianSchedule> schedules = activeSchedules(doctor.getId(), date);
        if (schedules.isEmpty()) {
            throw new HmsDomainException(BAD_REQUEST, "Doctor has no active schedule for " + date.getDayOfWeek());
        }
        if (isAway(doctor, date)) {
            throw new HmsDomainException(CONFLICT, PersonNames.of(doctor.getEmployee()) + " is on leave that day");
        }
        Integer minutes = openTimes(schedules, date).get(time);
        if (minutes == null) {
            throw new HmsDomainException(BAD_REQUEST, "Requested time does not match an available slot");
        }
        if (overlapsAny(appointmentRepository.findByDoctorProfileIdAndDateAndStatusNotIn(
                doctor.getId(), date, NON_BLOCKING_STATUSES), time, minutes)) {
            throw new HmsDomainException(CONFLICT, "Slot is already booked");
        }
        return minutes;
    }

    private boolean isAway(DoctorProfile doctor, LocalDate date) {
        return !staffAbsenceRepository.findActiveOf(doctor.getEmployee().getId(), date, date).isEmpty();
    }

    private List<PhysicianSchedule> activeSchedules(Long doctorProfileId, LocalDate date) {
        String dayOfWeek = date.getDayOfWeek().name().substring(0, 3);
        return physicianScheduleRepository.findActiveByDoctorProfileIdAndDayOfWeek(doctorProfileId, dayOfWeek);
    }

    /** Slot times of the schedules on that date, each with its length in minutes. A slot can be booked until it ends, so a walk-in can take the current one. */
    static TreeMap<LocalTime, Integer> openTimes(List<PhysicianSchedule> schedules, LocalDate date) {
        LocalDateTime now = LocalDateTime.now();
        TreeMap<LocalTime, Integer> times = new TreeMap<>();
        for (PhysicianSchedule schedule : schedules) {
            int step = schedule.getSlotMinutes();
            int end = minutesOfDay(schedule.getEndTime());
            for (int minute = minutesOfDay(schedule.getStartTime()); step > 0 && minute < end; minute += step) {
                LocalTime time = LocalTime.of(minute / 60, minute % 60);
                if (date.atTime(time).plusMinutes(step).isAfter(now)) {
                    times.put(time, step);
                }
            }
        }
        return times;
    }

    /** True when the slot shares any minute with one of the appointments, also when they do not start together. */
    static boolean overlapsAny(List<Appointment> booked, LocalTime slot, int slotMinutes) {
        int start = minutesOfDay(slot);
        return booked.stream().anyMatch(appointment -> {
            int bookedStart = minutesOfDay(appointment.getTime());
            return bookedStart < start + slotMinutes && start < bookedStart + appointment.getDurationMinutes();
        });
    }

    private static int minutesOfDay(LocalTime time) {
        return time.getHour() * 60 + time.getMinute();
    }

    private String nextAppointmentNo(LocalDate date) {
        int year = date.getYear();
        sequenceRepository.ensureYear(year);
        AppointmentNumberSequence sequence = sequenceRepository.findByYearForUpdate(year)
                .orElseThrow(() -> new HmsDomainException(CONFLICT, "Unable to allocate appointment number"));
        int next = sequence.getNextValue();
        if (next > 99999) {
            throw new HmsDomainException(CONFLICT, "Appointment number sequence exhausted for " + year);
        }
        sequence.setNextValue(next + 1);
        sequenceRepository.save(sequence);
        return "APT-%d-%05d".formatted(year, next);
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AppointmentResponse toResponse(Appointment appointment) {
        return toResponse(appointment, staffAbsenceRepository.findActiveOf(
                appointment.getDoctorProfile().getEmployee().getId(), appointment.getDate(), appointment.getDate()));
    }

    private AppointmentResponse toResponse(Appointment appointment, List<StaffAbsence> absences) {
        Long employeeId = appointment.getDoctorProfile().getEmployee().getId();
        Patient patient = appointment.getPatient();
        return new AppointmentResponse(
                appointment.getId(),
                appointment.getAppointmentNo(),
                patient == null ? null : patient.getId(),
                patient == null ? null : patient.getPatientNo(),
                patient == null ? null : PersonNames.of(patient),
                patient == null ? null : patient.getPhone(),
                appointment.getGuestFirstName() == null ? null : PersonNames.fullName(appointment.getGuestFirstName(),
                        appointment.getGuestMiddleName(), null, appointment.getGuestLastName(), null),
                appointment.getGuestFirstName(),
                appointment.getGuestMiddleName(),
                appointment.getGuestLastName(),
                appointment.getGuestPhone(),
                appointment.getGuestEmail(),
                appointment.getGuestBirthDate(),
                appointment.getGuestSex(),
                appointment.getGuestAddress(),
                appointment.getGuestBloodType(),
                appointment.getGuestVisitedBefore(),
                appointment.getGuestPatientIdProvided(),
                appointment.getDoctorProfile().getId(),
                PersonNames.of(appointment.getDoctorProfile().getEmployee()),
                appointment.getDoctorProfile().getEmployee().getDepartment() == null
                        ? null : appointment.getDoctorProfile().getEmployee().getDepartment().getName(),
                appointment.getDate(),
                appointment.getTime(),
                appointment.getType(),
                appointment.getReason(),
                appointment.getAdditionalNotes(),
                appointment.getStatus(),
                appointment.getRescheduleCount(),
                appointment.getSource(),
                appointment.getCancellationReason(),
                appointment.getCancellationNote(),
                appointment.getCancelledAt(),
                PersonNames.of(appointment.getCancelledBy()),
                AppointmentStatus.WAITING.contains(appointment.getStatus()) && absences.stream().anyMatch(absence ->
                        absence.getEmployee().getId().equals(employeeId) && absence.includes(appointment.getDate()))
        );
    }
}
