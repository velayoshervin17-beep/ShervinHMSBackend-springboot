package com.shervin_hms_project.hms.service.outpatient;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientConsultationRequest;
import com.shervin_hms_project.hms.dto.outpatient.AddOutpatientPrescriptionRequest;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientConsultationResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientHistoryResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientPrescriptionResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitFilter;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVisitResponse;
import com.shervin_hms_project.hms.dto.outpatient.OutpatientVitalSignResponse;
import com.shervin_hms_project.hms.dto.outpatient.StartOutpatientVisitRequest;
import com.shervin_hms_project.hms.dto.scheduling.UpdateAppointmentStatusRequest;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.OutpatientConsultation;
import com.shervin_hms_project.hms.entity.OutpatientPrescription;
import com.shervin_hms_project.hms.entity.OutpatientVisit;
import com.shervin_hms_project.hms.entity.OutpatientVitalSign;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.OutpatientVisitStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.OutpatientConsultationRepository;
import com.shervin_hms_project.hms.repository.OutpatientPrescriptionRepository;
import com.shervin_hms_project.hms.repository.OutpatientVisitRepository;
import com.shervin_hms_project.hms.repository.OutpatientVitalSignRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.scheduling.AppointmentService;
import com.shervin_hms_project.hms.util.PersonNames;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;
import static com.shervin_hms_project.hms.util.TextValues.trimToNull;

@Service
@RequiredArgsConstructor
public class OutpatientVisitServiceImpl implements OutpatientVisitService {

    private static final String MODULE = "OUTPATIENT_VISITS";
    private static final int MAX_PAGE_SIZE = 200;

    private final OutpatientVisitRepository visitRepository;
    private final OutpatientConsultationRepository consultationRepository;
    private final OutpatientPrescriptionRepository prescriptionRepository;
    private final OutpatientVitalSignRepository vitalSignRepository;
    private final AppointmentRepository appointmentRepository;
    private final PatientRepository patientRepository;
    private final AppointmentService appointmentService;
    private final CurrentUserService currentUserService;
    private final RbacPermissionEvaluator rbac;
    private final AuditService auditService;

    @Override
    @Transactional(readOnly = true)
    public PageResponse<OutpatientVisitResponse> search(OutpatientVisitFilter filter, boolean ascending, int page, int size) {
        Specification<OutpatientVisit> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            Join<OutpatientVisit, Appointment> appointment = root.join("appointment", JoinType.INNER);
            if (filter.date() != null) {
                all.add(cb.equal(appointment.get("date"), filter.date()));
            }
            if (filter.from() != null) {
                all.add(cb.greaterThanOrEqualTo(appointment.get("date"), filter.from()));
            }
            if (filter.to() != null) {
                all.add(cb.lessThanOrEqualTo(appointment.get("date"), filter.to()));
            }
            if (filter.status() != null && !filter.status().isEmpty()) {
                all.add(root.get("status").in(filter.status()));
            }
            if (filter.appointmentId() != null) {
                all.add(cb.equal(appointment.get("id"), filter.appointmentId()));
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
            String q = trimToNull(filter.q());
            if (q != null) {
                String pattern = "%" + q.toLowerCase() + "%";
                Join<OutpatientVisit, Patient> patient = root.join("patient", JoinType.INNER);
                all.add(cb.or(
                        cb.like(cb.lower(root.get("visitNo")), pattern),
                        cb.like(cb.lower(appointment.get("appointmentNo")), pattern),
                        cb.like(cb.lower(patient.get("patientNo")), pattern),
                        cb.like(cb.lower(patient.get("phone")), pattern),
                        cb.like(cb.lower(cb.concat(cb.concat(patient.get("firstName"), " "), patient.get("lastName"))), pattern),
                        cb.like(cb.lower(cb.concat(cb.concat(patient.get("lastName"), " "), patient.get("firstName"))), pattern)));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        Sort order = Sort.by(ascending ? Sort.Order.asc("startedAt") : Sort.Order.desc("startedAt"), Sort.Order.asc("id"));
        Page<OutpatientVisit> found = visitRepository.findAll(matching,
                PageRequest.of(Math.max(page, 0), Math.clamp(size, 1, MAX_PAGE_SIZE), order));
        return PageResponse.of(found, this::toResponse);
    }

    @Override
    @Transactional
    public OutpatientVisitResponse start(StartOutpatientVisitRequest request) {
        Appointment appointment = appointmentRepository.findById(request.appointmentId())
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Appointment not found"));
        if (appointment.getStatus() != AppointmentStatus.CHECKED_IN) {
            throw new HmsDomainException(CONFLICT, "An OPD visit can only start from a checked-in appointment");
        }
        if (appointment.getPatient() == null) {
            throw new HmsDomainException(CONFLICT, "Link the guest to a patient record before starting an OPD visit");
        }
        if (visitRepository.findByAppointmentId(appointment.getId()).isPresent()) {
            throw new HmsDomainException(CONFLICT, "An OPD visit already exists for this appointment");
        }
        User user = currentUserService.requireUser();
        boolean manage = rbac.can(MODULE, "MANAGE");
        if (!manage && currentUserService.isActiveDoctor()) {
            Employee own = user.getEmployee();
            if (own == null || !appointment.getDoctorProfile().getEmployee().getId().equals(own.getId())) {
                throw new HmsDomainException(FORBIDDEN, "Doctors can only start OPD visits for their own appointments");
            }
        }
        // The number is assigned after insert, the same way admissions get ADM-yyyy-NNNNN.
        OutpatientVisit visit = visitRepository.save(OutpatientVisit.builder()
                .visitNo("TMP-" + UUID.randomUUID().toString().replace("-", "").substring(0, 16))
                .appointment(appointment)
                .patient(appointment.getPatient())
                .doctorProfile(appointment.getDoctorProfile())
                .status(OutpatientVisitStatus.IN_PROGRESS)
                .startedAt(LocalDateTime.now())
                .build());
        visit.setVisitNo("OPD-%d-%05d".formatted(LocalDate.now().getYear(), visit.getId()));
        visit = visitRepository.saveAndFlush(visit);

        auditService.log(AuditLogRequest.builder()
                .module(MODULE)
                .action("START_OUTPATIENT_VISIT")
                .entityType("OUTPATIENT_VISIT")
                .entityId(visit.getId())
                .description("Started outpatient visit " + visit.getVisitNo() + " for patient " + appointment.getPatient().getPatientNo())
                .newValues(Map.of("visitNo", visit.getVisitNo(), "appointmentNo", appointment.getAppointmentNo()))
                .build());
        return toResponse(visit);
    }

    @Override
    @Transactional(readOnly = true)
    public OutpatientVisitResponse get(Long visitId) {
        return toResponse(requireVisit(visitId));
    }

    @Override
    @Transactional(readOnly = true)
    public List<OutpatientConsultationResponse> getConsultations(Long visitId) {
        requireVisit(visitId);
        return consultationRepository.findByVisitIdOrderByRecordedAtDescIdDesc(visitId).stream()
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public OutpatientConsultationResponse addConsultation(Long visitId, AddOutpatientConsultationRequest request) {
        OutpatientVisit visit = requireOpenVisit(visitId);
        User author = requireClinicalAuthor();
        OutpatientConsultation saved = consultationRepository.save(OutpatientConsultation.builder()
                .visit(visit)
                .patient(visit.getPatient())
                .type(request.type())
                .diagnosis(trimToNull(request.diagnosis()))
                .plan(trimToNull(request.plan()))
                .note(trimToNull(request.note()))
                .recordedAt(LocalDateTime.now())
                .author(author)
                .build());
        auditService.log(AuditLogRequest.builder()
                .module(MODULE)
                .action("ADD_OUTPATIENT_CONSULTATION")
                .entityType("OUTPATIENT_CONSULTATION")
                .entityId(saved.getId())
                .description("Added a consultation note to outpatient visit " + visit.getVisitNo())
                .newValues(Map.of("visitId", visit.getId(), "type", saved.getType().name()))
                .build());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OutpatientPrescriptionResponse> getPrescriptions(Long visitId) {
        requireVisit(visitId);
        return prescriptionRepository.findByVisitIdOrderByPrescribedAtDescIdDesc(visitId).stream()
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional
    public OutpatientPrescriptionResponse addPrescription(Long visitId, AddOutpatientPrescriptionRequest request) {
        OutpatientVisit visit = requireOpenVisit(visitId);
        User prescriber = requireClinicalAuthor();
        OutpatientPrescription saved = prescriptionRepository.save(OutpatientPrescription.builder()
                .visit(visit)
                .patient(visit.getPatient())
                .medicationName(trimToNull(request.medicationName()))
                .dose(trimToNull(request.dose()))
                .unit(trimToNull(request.unit()))
                .route(trimToNull(request.route()))
                .frequency(trimToNull(request.frequency()))
                .duration(trimToNull(request.duration()))
                .instructions(trimToNull(request.instructions()))
                .prescribingDoctor(prescriber)
                .prescribedAt(LocalDateTime.now())
                .build());
        auditService.log(AuditLogRequest.builder()
                .module(MODULE)
                .action("ADD_OUTPATIENT_PRESCRIPTION")
                .entityType("OUTPATIENT_PRESCRIPTION")
                .entityId(saved.getId())
                .description("Prescribed " + saved.getMedicationName() + " in outpatient visit " + visit.getVisitNo())
                .newValues(Map.of("visitId", visit.getId(), "medicationName", saved.getMedicationName()))
                .build());
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<OutpatientVitalSignResponse> getVitalSigns(Long visitId) {
        requireVisit(visitId);
        return vitalSignRepository.findByVisitIdOrderByRecordedAtDescIdDesc(visitId).stream()
                .map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public OutpatientVitalSignResponse latestVitalSigns(Long visitId) {
        requireVisit(visitId);
        return vitalSignRepository.findFirstByVisitIdOrderByRecordedAtDescIdDesc(visitId)
                .map(this::toResponse)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "No vital signs recorded for this visit"));
    }

    @Override
    @Transactional
    public OutpatientVitalSignResponse addVitalSigns(Long visitId, RecordVitalSignRequest request) {
        OutpatientVisit visit = requireOpenVisit(visitId);
        OutpatientVitalSign saved = vitalSignRepository.save(OutpatientVitalSign.builder()
                .visit(visit)
                .recordedAt(LocalDateTime.now())
                .systolic(request.systolic())
                .diastolic(request.diastolic())
                .heartRate(request.heartRate())
                .respiratoryRate(request.respiratoryRate())
                .temperature(request.temperature())
                .spo2(request.spo2())
                .painScore(request.painScore())
                .weightKg(request.weightKg())
                .notes(trimToNull(request.notes()))
                .recordedBy(currentUserService.requireUser())
                .build());
        auditService.log(AuditLogRequest.builder()
                .module(MODULE)
                .action("RECORD_OUTPATIENT_VITAL_SIGNS")
                .entityType("OUTPATIENT_VITAL_SIGN")
                .entityId(saved.getId())
                .description("Recorded vital signs for outpatient visit " + visit.getVisitNo())
                .newValues(Map.of("visitId", visit.getId(), "systolic", saved.getSystolic(), "diastolic", saved.getDiastolic()))
                .build());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public OutpatientVisitResponse complete(Long visitId) {
        OutpatientVisit visit = requireOpenVisit(visitId);
        User user = currentUserService.requireUser();
        Employee own = user.getEmployee();
        boolean ownDoctor = currentUserService.isActiveDoctor() && own != null
                && visit.getDoctorProfile().getEmployee().getId().equals(own.getId());
        if (!ownDoctor && !rbac.can(MODULE, "MANAGE")) {
            throw new HmsDomainException(FORBIDDEN, "Only the visit's doctor can complete an OPD visit");
        }
        if (consultationRepository.findByVisitIdOrderByRecordedAtDescIdDesc(visitId).isEmpty()) {
            throw new HmsDomainException(CONFLICT, "Write a consultation note before completing the visit");
        }
        visit.setStatus(OutpatientVisitStatus.COMPLETED);
        visit.setCompletedAt(LocalDateTime.now());
        visitRepository.save(visit);
        // Keep the appointment lifecycle in step without changing the appointment service.
        appointmentService.changeStatus(visit.getAppointment().getId(),
                new UpdateAppointmentStatusRequest(AppointmentStatus.COMPLETED, null, null));
        auditService.log(AuditLogRequest.builder()
                .module(MODULE)
                .action("COMPLETE_OUTPATIENT_VISIT")
                .entityType("OUTPATIENT_VISIT")
                .entityId(visit.getId())
                .description("Completed outpatient visit " + visit.getVisitNo())
                .oldValues(Map.of("status", OutpatientVisitStatus.IN_PROGRESS.name()))
                .newValues(Map.of("status", OutpatientVisitStatus.COMPLETED.name()))
                .build());
        return toResponse(visit);
    }

    @Override
    @Transactional(readOnly = true)
    public OutpatientHistoryResponse patientHistory(Long patientId) {
        if (!patientRepository.existsById(patientId)) {
            throw new HmsDomainException(NOT_FOUND, "Patient not found");
        }
        return new OutpatientHistoryResponse(
                visitRepository.findByPatientIdOrderByStartedAtDescIdDesc(patientId).stream().map(this::toResponse).toList(),
                consultationRepository.findByPatientIdOrderByRecordedAtDescIdDesc(patientId).stream().map(this::toResponse).toList(),
                prescriptionRepository.findByPatientIdOrderByPrescribedAtDescIdDesc(patientId).stream().map(this::toResponse).toList());
    }

    private OutpatientVisit requireVisit(Long visitId) {
        return visitRepository.findById(visitId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Outpatient visit not found"));
    }

    private OutpatientVisit requireOpenVisit(Long visitId) {
        OutpatientVisit visit = requireVisit(visitId);
        if (visit.getStatus() != OutpatientVisitStatus.IN_PROGRESS) {
            throw new HmsDomainException(CONFLICT, "This outpatient visit is closed");
        }
        return visit;
    }

    /** Notes and prescriptions are signed by a doctor, or by staff given the module's special action. */
    private User requireClinicalAuthor() {
        User user = currentUserService.requireUser();
        if (!currentUserService.isActiveDoctor() && !rbac.can(MODULE, "MANAGE")) {
            throw new HmsDomainException(FORBIDDEN, "Only a doctor can write consultation notes and prescriptions");
        }
        return user;
    }

    private OutpatientVisitResponse toResponse(OutpatientVisit visit) {
        Appointment appointment = visit.getAppointment();
        Patient patient = visit.getPatient();
        Employee doctor = visit.getDoctorProfile().getEmployee();
        return new OutpatientVisitResponse(
                visit.getId(),
                visit.getVisitNo(),
                appointment.getId(),
                appointment.getAppointmentNo(),
                appointment.getDate(),
                appointment.getTime(),
                patient.getId(),
                patient.getPatientNo(),
                PersonNames.of(patient),
                visit.getDoctorProfile().getId(),
                PersonNames.of(doctor),
                doctor.getDepartment() == null ? null : doctor.getDepartment().getName(),
                visit.getStatus(),
                visit.getStartedAt(),
                visit.getCompletedAt());
    }

    private OutpatientConsultationResponse toResponse(OutpatientConsultation c) {
        return new OutpatientConsultationResponse(
                c.getId(), c.getVisit().getId(), c.getVisit().getVisitNo(), c.getPatient().getId(),
                c.getType(), c.getDiagnosis(), c.getPlan(), c.getNote(), c.getRecordedAt(), PersonNames.of(c.getAuthor()));
    }

    private OutpatientPrescriptionResponse toResponse(OutpatientPrescription p) {
        return new OutpatientPrescriptionResponse(
                p.getId(), p.getVisit().getId(), p.getVisit().getVisitNo(), p.getPatient().getId(),
                p.getMedicationName(), p.getDose(), p.getUnit(), p.getRoute(), p.getFrequency(),
                p.getDuration(), p.getInstructions(), PersonNames.of(p.getPrescribingDoctor()), p.getPrescribedAt());
    }

    private OutpatientVitalSignResponse toResponse(OutpatientVitalSign v) {
        return new OutpatientVitalSignResponse(
                v.getId(), v.getVisit().getId(), v.getRecordedAt(),
                v.getSystolic() + "/" + v.getDiastolic(),
                v.getSystolic(), v.getDiastolic(), v.getHeartRate(), v.getRespiratoryRate(),
                v.getTemperature(), v.getSpo2(), v.getPainScore(), v.getWeightKg(), v.getNotes(),
                PersonNames.of(v.getRecordedBy()));
    }
}
