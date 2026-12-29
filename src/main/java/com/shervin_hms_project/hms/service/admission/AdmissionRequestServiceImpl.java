package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admission.AdmissionRequestFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionRequestResponse;
import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequestRequest;
import com.shervin_hms_project.hms.dto.admission.FreeBedsResponse;
import com.shervin_hms_project.hms.dto.admission.PatientSummary;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.entity.AdmissionRequest;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.AdmissionRequestRejectedEvent;
import com.shervin_hms_project.hms.notification.event.AdmissionRequestedEvent;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.AdmissionRequestRepository;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class AdmissionRequestServiceImpl implements AdmissionRequestService {

    private static final int MAX_PAGE_SIZE = 200;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final PatientRepository patientRepository;
    private final AdmissionRepository admissionRepository;
    private final WardRepository wardRepository;
    private final BedAvailability bedAvailability;
    private final DepartmentRepository departmentRepository;
    private final CurrentUserService currentUserService;
    private final UserRepository userRepository;
    private final ApplicationEventPublisher eventPublisher;
    private final AuditService auditService;

    @Override
    @Transactional
    public AdmissionRequestResponse create(CreateAdmissionRequestRequest request) {
        Patient patient = patientRepository.findById(request.patientId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Patient not found"));
        DoctorProfile doctor = currentUserService.requireResponsibleDoctor(request.requestingDoctorId());
        if (admissionRepository.existsByPatientIdAndStatus(patient.getId(), AdmissionStatus.ADMITTED)) {
            throw new HmsDomainException(CONFLICT, "Patient already has an active admission");
        }
        if (admissionRequestRepository.existsByPatientIdAndStatusIn(patient.getId(), List.of(AdmissionRequestStatus.REQUESTED))) {
            throw new HmsDomainException(CONFLICT, "Patient already has an open admission request");
        }
        Ward requestedWard = request.requestedWardId() == null ? null : wardRepository.findById(request.requestedWardId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Ward not found"));
        Department department = departmentRepository.findById(request.departmentId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Department not found"));

        AdmissionPriority priority = request.priority() == null ? AdmissionPriority.NORMAL : request.priority();
        AdmissionRequest saved = admissionRequestRepository.save(AdmissionRequest.builder()
                .patient(patient)
                .requestingDoctor(doctor)
                .department(department)
                .reason(trimToNull(request.reason()))
                .provisionalDiagnosis(trimToNull(request.provisionalDiagnosis()))
                .requestedWard(requestedWard)
                .levelOfCare(request.levelOfCare())
                .instructions(trimToNull(request.instructions()))
                .priority(priority)
                .status(AdmissionRequestStatus.REQUESTED)
                .requestedAt(LocalDateTime.now())
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("ADMISSION_REQUESTS")
                .action("CREATE_ADMISSION_REQUEST")
                .entityType("ADMISSION_REQUEST")
                .entityId(saved.getId())
                .description("Created admission request " + saved.getId())
                .newValues(Map.of(
                        "patientId", patient.getId(),
                        "requestingDoctorId", doctor.getId(),
                        "priority", priority.name()))
                .build());

        eventPublisher.publishEvent(new AdmissionRequestedEvent(
                saved.getId(), priority.name(), currentUserService.requireUser().getId()));

        return toResponse(saved);
    }

    @Override
    @Transactional
    public AdmissionRequestResponse reject(Long admissionRequestId) {
        AdmissionRequest request = lockRequest(admissionRequestId);
        requireOpen(request);
        User rejectedBy = currentUserService.requireUser();
        request.setStatus(AdmissionRequestStatus.REJECTED);
        request.setReservedBed(null);
        request.setDecidedAt(LocalDateTime.now());
        request.setDecidedBy(rejectedBy);
        AdmissionRequest saved = admissionRequestRepository.save(request);
        audit("REJECT_ADMISSION_REQUEST", saved, Map.of("status", AdmissionRequestStatus.REQUESTED.name()),
                Map.of("status", saved.getStatus().name()));

        Long doctorUserId = userRepository
                .findByEmployeeIdAndIsActiveTrue(saved.getRequestingDoctor().getEmployee().getId())
                .map(User::getId)
                .orElse(null);
        eventPublisher.publishEvent(new AdmissionRequestRejectedEvent(saved.getId(), doctorUserId, rejectedBy.getId()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public FreeBedsResponse freeBeds(Long forRequestId) {
        List<Bed> beds = bedAvailability.freeBeds(forRequestId);
        Map<Long, List<Sex>> roommates = admissionRepository
                .findRoommates(beds.stream().map(bed -> bed.getRoom().getId()).distinct().toList()).stream()
                .collect(Collectors.groupingBy(AdmissionRepository.Roommate::getRoomId,
                        Collectors.mapping(AdmissionRepository.Roommate::getSex, Collectors.toList())));
        return new FreeBedsResponse(beds.stream()
                .map(bed -> FreeBedsResponse.FreeBed.of(bed, roommates.getOrDefault(bed.getRoom().getId(), List.of()))).toList());
    }

    @Override
    @Transactional
    public AdmissionRequestResponse reserveBed(Long admissionRequestId, Long bedId) {
        // The bed is locked before the request, in the same order as when a patient is admitted.
        Bed bed = bedAvailability.lockFreeBed(bedId, admissionRequestId);
        AdmissionRequest request = lockRequest(admissionRequestId);
        requireOpen(request);
        request.setReservedBed(bed);
        AdmissionRequest saved = admissionRequestRepository.saveAndFlush(request);
        audit("RESERVE_BED", saved, Map.of(), Map.of("bedId", bedId));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public AdmissionRequestResponse cancel(Long admissionRequestId, String reason) {
        AdmissionRequest request = lockRequest(admissionRequestId);
        requireOpen(request);
        String oldStatus = request.getStatus().name();
        request.setStatus(AdmissionRequestStatus.CANCELLED);
        request.setCancelReason(reason.trim());
        request.setReservedBed(null);
        AdmissionRequest saved = admissionRequestRepository.save(request);
        audit("CANCEL_ADMISSION_REQUEST", saved, Map.of("status", oldStatus),
                Map.of("status", saved.getStatus().name(), "reason", saved.getCancelReason()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public AdmissionRequestResponse get(Long admissionRequestId) {
        return toResponse(admissionRequestRepository.findById(admissionRequestId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission request not found")));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<AdmissionRequestResponse> search(AdmissionRequestFilter filter, int page, int size) {
        Specification<AdmissionRequest> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (filter.q() != null && !filter.q().isBlank()) {
                all.add(PatientSearch.matches(cb, root.get("patient"), filter.q()));
            }
            if (filter.status() != null && !filter.status().isEmpty()) {
                all.add(root.get("status").in(filter.status()));
            }
            if (filter.doctorId() != null) {
                all.add(cb.equal(root.get("requestingDoctor").get("id"), filter.doctorId()));
            }
            if (filter.patientId() != null && !filter.patientId().isEmpty()) {
                all.add(root.get("patient").get("id").in(filter.patientId()));
            }
            if (filter.priority() != null) {
                all.add(cb.equal(root.get("priority"), filter.priority()));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        return PageResponse.of(admissionRequestRepository.findAll(matching, PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "requestedAt", "id"))), this::toResponse);
    }

    private AdmissionRequest lockRequest(Long admissionRequestId) {
        return admissionRequestRepository.findByIdForUpdate(admissionRequestId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Admission request not found"));
    }

    private void requireOpen(AdmissionRequest request) {
        if (request.getStatus() != AdmissionRequestStatus.REQUESTED) {
            throw new HmsDomainException(CONFLICT, "This request is already closed");
        }
    }

    private void audit(String action, AdmissionRequest request, Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module("ADMISSION_REQUESTS")
                .action(action)
                .entityType("ADMISSION_REQUEST")
                .entityId(request.getId())
                .description(action + " " + request.getId())
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }

    private String trimToNull(String value) {
        if (value == null) {
            return null;
        }
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }

    private AdmissionRequestResponse toResponse(AdmissionRequest request) {
        return new AdmissionRequestResponse(
                request.getId(),
                request.getPatient().getId(),
                request.getRequestingDoctor().getId(),
                request.getDepartment().getId(),
                request.getReason(),
                request.getPriority(),
                request.getStatus(),
                request.getRequestedAt(),
                request.getDecidedAt(),
                request.getDecidedBy() == null ? null : request.getDecidedBy().getId(),
                PatientSummary.of(request.getPatient()),
                PersonNames.of(request.getRequestingDoctor().getEmployee()),
                request.getDepartment().getName(),
                request.getProvisionalDiagnosis(),
                request.getRequestedWard() == null ? null : request.getRequestedWard().getId(),
                request.getRequestedWard() == null ? null : request.getRequestedWard().getName(),
                request.getLevelOfCare(),
                request.getInstructions(),
                PersonNames.of(request.getDecidedBy()),
                BedLocation.of(request.getReservedBed()),
                request.getStatus() == AdmissionRequestStatus.FULFILLED
                        ? admissionRepository.findIdByAdmissionRequestId(request.getId()).orElse(null) : null,
                request.getCancelReason()
        );
    }
}
