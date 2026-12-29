package com.shervin_hms_project.hms.service.admission;import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admission.AdmissionFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionResponse;
import com.shervin_hms_project.hms.dto.admission.BedAssignmentResponse;
import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.DischargeAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.TransferAdmissionRequest;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.AdmissionRequest;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.BedAssignment;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.Discharge;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.BedStatus;
import com.shervin_hms_project.hms.enums.DischargeStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.PatientAdmittedEvent;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.AdmissionRequestRepository;
import com.shervin_hms_project.hms.repository.BedAssignmentRepository;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DischargeRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.nursing.NurseCoverService;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class AdmissionServiceImpl implements AdmissionService {

    private static final int MAX_PAGE_SIZE = 200;

    private final AdmissionRepository admissionRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final PatientRepository patientRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final BedAvailability bedAvailability;
    private final BedAssignmentRepository bedAssignmentRepository;
    private final DepartmentRepository departmentRepository;
    private final DischargeRepository dischargeRepository;
    private final NurseAssignmentRepository nurseAssignmentRepository;
    private final NurseCoverService nurseCoverService;
    private final CurrentUserService currentUserService;
    private final AdmissionMapper admissionMapper;
    private final AuditService auditService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public AdmissionResponse create(CreateAdmissionRequest request) {
        Patient patient = patientRepository.findByIdForUpdate(request.patientId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Patient not found"));
        DoctorProfile doctor = doctorProfileRepository.findById(request.attendingDoctorId())
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found"));
        if (admissionRepository.existsByPatientIdAndStatus(patient.getId(), AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "Patient already has an active admission");
        }
        Bed bed = bedAvailability.lockFreeBed(request.bedId(), request.admissionRequestId());
        Ward ward = bed.getRoom().getWard();
        if (!ward.getId().equals(request.wardId())) {
            throw new HmsDomainException(BAD_REQUEST, "The bed is not in this ward");
        }

        AdmissionRequest admissionRequest = null;
        if (request.admissionRequestId() != null) {
            admissionRequest = admissionRequestRepository.findByIdForUpdate(request.admissionRequestId())
                    .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Admission request not found"));
            if (admissionRequest.getStatus() != AdmissionRequestStatus.REQUESTED) {
                throw new HmsDomainException(BAD_REQUEST, "This admission request is already closed");
            }
            if (!admissionRequest.getPatient().getId().equals(patient.getId())) {
                throw new HmsDomainException(BAD_REQUEST, "The admission request is for another patient");
            }
            if (admissionRepository.existsByAdmissionRequestId(admissionRequest.getId())) {
                throw new HmsDomainException(CONFLICT, "Admission request has already been fulfilled");
            }
        }
        Department department = request.departmentId() == null
                ? admissionRequest == null ? null : admissionRequest.getDepartment()
                : departmentRepository.findById(request.departmentId())
                        .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Department not found"));

        Admission admission = Admission.builder()
                .admissionNo("ADM-TEMP-" + UUID.randomUUID().toString().substring(0, 18))
                .patient(patient)
                .admissionRequest(admissionRequest)
                .attendingDoctor(doctor)
                .bed(bed)
                .ward(ward)
                .status(AdmissionStatus.ADMITTED)
                .admittedAt(LocalDateTime.now())
                .department(department)
                .type(request.type())
                .reason(firstText(request.reason(), admissionRequest, AdmissionRequest::getReason))
                .provisionalDiagnosis(firstText(request.provisionalDiagnosis(), admissionRequest,
                        AdmissionRequest::getProvisionalDiagnosis))
                .instructions(firstText(request.instructions(), admissionRequest, AdmissionRequest::getInstructions))
                .build();

        Admission saved = admissionRepository.save(admission);
        saved.setAdmissionNo("ADM-%d-%05d".formatted(LocalDate.now().getYear(), saved.getId()));
        saved = admissionRepository.save(saved);

        startBedStay(saved, bed, saved.getAdmittedAt(), "Initial bed");

        if (admissionRequest != null) {
            admissionRequest.setStatus(AdmissionRequestStatus.FULFILLED);
            admissionRequest.setReservedBed(null);
            admissionRequestRepository.save(admissionRequest);
        }

        Map<String, Object> logged = new LinkedHashMap<>(Map.of(
                "admissionNo", saved.getAdmissionNo(),
                "patientId", patient.getId(),
                "bedId", bed.getId(),
                "wardId", ward.getId()));
        if (admissionRequest != null) {
            logged.put("admissionRequestId", admissionRequest.getId());
        }
        auditService.log(AuditLogRequest.builder()
                .module("ADMISSIONS")
                .action("CREATE_ADMISSION")
                .entityType("ADMISSION")
                .entityId(saved.getId())
                .description("Created admission " + saved.getAdmissionNo())
                .newValues(logged)
                .build());

        Set<Long> doctorUserIds = Stream.of(doctor, admissionRequest == null ? doctor : admissionRequest.getRequestingDoctor())
                .map(profile -> userRepository.findByEmployeeIdAndIsActiveTrue(profile.getEmployee().getId()))
                .flatMap(Optional::stream).map(User::getId).collect(Collectors.toSet());
        eventPublisher.publishEvent(new PatientAdmittedEvent(saved.getId(), saved.getAdmissionNo(),
                "%s, room %s, bed %s".formatted(ward.getName(), bed.getRoom().getNumber(), bed.getNumber()),
                doctorUserIds, currentUserService.requireUser().getId()));

        return admissionMapper.toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AdmissionResponse get(Long admissionId) {
        return admissionMapper.toResponse(findAdmission(admissionId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdmissionResponse> search(AdmissionFilter filter, int page, int size) {
        Page<Admission> result = admissionRepository.findAll(matching(filter), PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "admittedAt", "id")));
        return new PageResponse<>(admissionMapper.toResponses(result.getContent()), result.getNumber(),
                result.getSize(), result.getTotalElements(), result.getTotalPages());
    }

    @Override
    @Transactional(readOnly = true)
    public List<BedAssignmentResponse> getBedHistory(Long admissionId) {
        findAdmission(admissionId);
        return bedAssignmentRepository.findByAdmissionIdOrderByStartedAtDescIdDesc(admissionId).stream()
                .map(stay -> new BedAssignmentResponse(stay.getId(), BedLocation.of(stay.getBed()),
                        stay.getStartedAt(), stay.getEndedAt(), stay.getReason(), PersonNames.of(stay.getAssignedBy())))
                .toList();
    }

    @Override
    @Transactional
    public AdmissionResponse transfer(Long admissionId, TransferAdmissionRequest request) {
        Admission admission = admissionRepository.findByIdForUpdate(admissionId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission not found"));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new HmsDomainException(CONFLICT, "Only admitted patients can be transferred");
        }
        Bed oldBed = admission.getBed();
        if (oldBed.getId().equals(request.bedId())) {
            throw new HmsDomainException(BAD_REQUEST, "The patient is already in this bed");
        }
        Long oldWardId = admission.getWard().getId();
        Bed newBed = bedAvailability.lockFreeBed(request.bedId(), null);
        LocalDateTime now = LocalDateTime.now();
        endBedStay(admission, now);
        startBedStay(admission, newBed, now, request.reason().trim());
        admission.setBed(newBed);
        admission.setWard(newBed.getRoom().getWard());
        Admission saved = admissionRepository.saveAndFlush(admission);
        if (!saved.getWard().getId().equals(oldWardId)) {
            // Nurses belong to one ward, so the new ward assigns its own.
            endNursing(admissionId, now);
        }
        auditService.log(AuditLogRequest.builder()
                .module("ADMISSIONS")
                .action("TRANSFER_PATIENT")
                .entityType("ADMISSION")
                .entityId(saved.getId())
                .description("Transferred admission " + saved.getAdmissionNo())
                .oldValues(Map.of("bedId", oldBed.getId()))
                .newValues(Map.of("bedId", newBed.getId()))
                .build());
        return admissionMapper.toResponse(saved);
    }

    @Override
    @Transactional
    public AdmissionResponse discharge(Long admissionId, DischargeAdmissionRequest request) {
        Admission admission = admissionRepository.findByIdForUpdate(admissionId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Admission not found"));
        if (admission.getStatus() != AdmissionStatus.ADMITTED) {
            throw new HmsDomainException(CONFLICT, "Only admitted patients can be discharged");
        }
        Discharge discharge = dischargeRepository.findByAdmissionId(admissionId)
                .orElseThrow(() -> new HmsDomainException(CONFLICT, "The doctor has not requested a discharge yet"));
        if (!discharge.isChecklistComplete()) {
            throw new HmsDomainException(CONFLICT, "Finish the discharge checklist before approving the discharge");
        }
        User authorizedBy = currentUserService.requireUser();
        LocalDateTime now = LocalDateTime.now();

        discharge.setStatus(DischargeStatus.COMPLETED);
        discharge.setApprovedBy(authorizedBy);
        discharge.setApprovedAt(now);
        dischargeRepository.save(discharge);

        endNursing(admissionId, now);

        admission.setStatus(AdmissionStatus.DISCHARGED);
        endBedStay(admission, now);
        admission.setDischargedAt(now);
        admission.setDischargeReason(trimToNull(request.reason()));
        admission.setDischargeAuthorizedBy(authorizedBy);
        Admission saved = admissionRepository.save(admission);

        auditService.log(AuditLogRequest.builder()
                .module("ADMISSIONS")
                .action("DISCHARGE_PATIENT")
                .entityType("ADMISSION")
                .entityId(saved.getId())
                .description("Discharged admission " + saved.getAdmissionNo())
                .oldValues(Map.of("status", AdmissionStatus.ADMITTED.name()))
                .newValues(Map.of("status", AdmissionStatus.DISCHARGED.name()))
                .build());

        return admissionMapper.toResponse(saved);
    }

    private void endNursing(Long admissionId, LocalDateTime at) {
        List<NurseAssignment> activeAssignments = nurseAssignmentRepository.findByAdmissionIdAndActiveTrue(admissionId);
        activeAssignments.forEach(assignment -> {
            assignment.setActive(false);
            assignment.setEndedAt(at);
        });
        nurseAssignmentRepository.saveAll(activeAssignments);
        nurseCoverService.endOfAdmission(admissionId);
    }

    private void startBedStay(Admission admission, Bed bed, LocalDateTime at, String reason) {
        bedAssignmentRepository.save(BedAssignment.builder()
                .admission(admission)
                .bed(bed)
                .startedAt(at)
                .reason(reason)
                .assignedBy(currentUserService.requireUser())
                .build());
    }

    /** The bed needs cleaning before the next patient. */
    private void endBedStay(Admission admission, LocalDateTime at) {
        bedAssignmentRepository.findByAdmissionIdAndEndedAtIsNull(admission.getId()).ifPresent(stay -> {
            stay.setEndedAt(at);
            bedAssignmentRepository.saveAndFlush(stay);
        });
        admission.getBed().setStatus(BedStatus.CLEANING);
    }

    private Specification<Admission> matching(AdmissionFilter filter) {
        return (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            String text = trimToNull(filter.q());
            if (text != null) {
                all.add(cb.or(
                        cb.like(cb.lower(root.get("admissionNo")), "%" + text.toLowerCase() + "%"),
                        PatientSearch.matches(cb, root.get("patient"), text)));
            }
            if (filter.status() != null) {
                all.add(cb.equal(root.get("status"), filter.status()));
            }
            if (filter.patientId() != null && !filter.patientId().isEmpty()) {
                all.add(root.get("patient").get("id").in(filter.patientId()));
            }
            if (filter.doctorId() != null) {
                all.add(cb.equal(root.get("attendingDoctor").get("id"), filter.doctorId()));
            }
            if (filter.departmentId() != null) {
                all.add(cb.equal(root.get("department").get("id"), filter.departmentId()));
            }
            if (filter.wardId() != null) {
                all.add(cb.equal(root.get("ward").get("id"), filter.wardId()));
            }
            if (filter.admittedOn() != null) {
                all.add(cb.greaterThanOrEqualTo(root.get("admittedAt"), filter.admittedOn().atStartOfDay()));
                all.add(cb.lessThan(root.get("admittedAt"), filter.admittedOn().plusDays(1).atStartOfDay()));
            }
            if (filter.nurseId() != null) {
                Subquery<Long> assigned = query.subquery(Long.class);
                var assignment = assigned.from(NurseAssignment.class);
                assigned.select(assignment.get("id")).where(
                        cb.equal(assignment.get("admission"), root),
                        cb.equal(assignment.get("nurseProfile").get("id"), filter.nurseId()),
                        cb.isTrue(assignment.get("active")));
                Subquery<Long> covered = query.subquery(Long.class);
                var cover = covered.from(NurseCover.class);
                covered.select(cover.get("id")).where(
                        cb.equal(cover.get("admission"), root),
                        cb.equal(cover.get("nurseProfile").get("id"), filter.nurseId()),
                        cb.equal(cover.get("date"), NursingSchedule.shiftDay(LocalDateTime.now())),
                        cb.isTrue(cover.get("active")));
                all.add(cb.or(cb.exists(assigned), cb.exists(covered)));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
    }

    /** What the admission staff typed, otherwise what the doctor wrote in the request. */
    private String firstText(String typed, AdmissionRequest request, Function<AdmissionRequest, String> fromRequest) {
        String text = trimToNull(typed);
        return text != null || request == null ? text : fromRequest.apply(request);
    }

    private Admission findAdmission(Long admissionId) {
        return admissionRepository.findById(admissionId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission not found"));
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
