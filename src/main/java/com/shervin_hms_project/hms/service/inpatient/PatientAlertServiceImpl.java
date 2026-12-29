package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertNoteRequest;
import com.shervin_hms_project.hms.dto.inpatient.PatientAlertResponse;
import com.shervin_hms_project.hms.dto.inpatient.ReportPatientAlertRequest;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.PatientAlert;
import com.shervin_hms_project.hms.entity.PatientAlertEvent;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.notification.event.PatientAlertReportedEvent;
import com.shervin_hms_project.hms.repository.PatientAlertRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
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

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class PatientAlertServiceImpl implements PatientAlertService {

    private static final int MAX_PAGE_SIZE = 200;

    private final PatientAlertRepository alertRepository;
    private final UserRepository userRepository;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;
    private final ApplicationEventPublisher eventPublisher;

    @Override
    @Transactional
    public PatientAlertResponse report(Long admissionId, ReportPatientAlertRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        User reporter = currentUserService.requireUser();
        DoctorProfile doctor = admission.getAttendingDoctor();

        PatientAlert alert = PatientAlert.builder()
                .admission(admission)
                .category(request.category())
                .description(request.description().trim())
                .symptoms(TextValues.trimToNull(request.symptoms()))
                .vitals(TextValues.trimToNull(request.vitals()))
                .actionsTaken(TextValues.trimToNull(request.actionsTaken()))
                .notes(TextValues.trimToNull(request.notes()))
                .urgent(request.urgent())
                .reportedAt(LocalDateTime.now())
                .reportedBy(reporter)
                .responsibleDoctor(doctor)
                .build();
        addEvent(alert, reporter, request.urgent() ? "Reported (urgent)" : "Reported");
        PatientAlert saved = alertRepository.save(alert);

        support.audit("PATIENT_ALERTS", "REPORT_PATIENT_ALERT", "PATIENT_ALERT", saved.getId(), admission,
                Map.of(), Map.of("category", saved.getCategory().name(), "urgent", saved.getUrgent()));

        Long doctorUserId = userRepository.findByEmployeeId(doctor.getEmployee().getId())
                .filter(user -> Boolean.TRUE.equals(user.getIsActive()))
                .map(User::getId)
                .orElse(null);
        eventPublisher.publishEvent(new PatientAlertReportedEvent(saved.getId(), admission.getAdmissionNo(),
                saved.getCategory().name(), saved.getUrgent(), doctorUserId, reporter.getId()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public PatientAlertResponse acknowledge(Long alertId) {
        PatientAlert alert = lockAlert(alertId);
        if (alert.getStatus() != PatientAlertStatus.NEW) {
            throw new HmsDomainException(CONFLICT, "Only new alerts can be acknowledged");
        }
        return moveTo(alert, PatientAlertStatus.ACKNOWLEDGED, "Acknowledged");
    }

    @Override
    @Transactional
    public PatientAlertResponse respond(Long alertId, PatientAlertNoteRequest request) {
        return moveTo(requireAcknowledged(alertId), PatientAlertStatus.UNDER_REVIEW, request.note().trim());
    }

    @Override
    @Transactional
    public PatientAlertResponse resolve(Long alertId, PatientAlertNoteRequest request) {
        return moveTo(requireAcknowledged(alertId), PatientAlertStatus.RESOLVED, request.note().trim());
    }

    @Override
    @Transactional(readOnly = true)
    public PatientAlertResponse get(Long alertId) {
        return alertRepository.findById(alertId)
                .map(this::toResponse)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient alert not found"));
    }

    @Override
    @Transactional(readOnly = true)
    public List<PatientAlertResponse> getByAdmission(Long admissionId) {
        support.findAdmission(admissionId);
        return alertRepository.findByAdmissionIdOrderByReportedAtDescIdDesc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<PatientAlertResponse> search(List<PatientAlertStatus> statuses, Long doctorId, int page, int size) {
        Specification<PatientAlert> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (statuses != null && !statuses.isEmpty()) {
                all.add(root.get("status").in(statuses));
            }
            if (doctorId != null) {
                all.add(cb.equal(root.get("responsibleDoctor").get("id"), doctorId));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        return PageResponse.of(alertRepository.findAll(matching, PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by(Sort.Direction.DESC, "reportedAt", "id"))), this::toResponse);
    }

    private PatientAlert lockAlert(Long alertId) {
        return alertRepository.findByIdForUpdate(alertId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Patient alert not found"));
    }

    private PatientAlert requireAcknowledged(Long alertId) {
        PatientAlert alert = lockAlert(alertId);
        if (alert.getStatus() == PatientAlertStatus.NEW) {
            throw new HmsDomainException(CONFLICT, "The alert must be acknowledged first");
        }
        if (alert.getStatus() == PatientAlertStatus.RESOLVED) {
            throw new HmsDomainException(CONFLICT, "The alert is already resolved");
        }
        return alert;
    }

    private PatientAlertResponse moveTo(PatientAlert alert, PatientAlertStatus status, String description) {
        String oldStatus = alert.getStatus().name();
        alert.setStatus(status);
        addEvent(alert, currentUserService.requireUser(), description);
        PatientAlert saved = alertRepository.save(alert);
        support.audit("PATIENT_ALERTS", "UPDATE_PATIENT_ALERT", "PATIENT_ALERT", saved.getId(), saved.getAdmission(),
                Map.of("status", oldStatus), Map.of("status", status.name()));
        return toResponse(saved);
    }

    private void addEvent(PatientAlert alert, User user, String description) {
        alert.getEvents().add(PatientAlertEvent.builder()
                .alert(alert)
                .eventAt(LocalDateTime.now())
                .status(alert.getStatus())
                .description(description)
                .performedBy(user)
                .build());
    }

    private PatientAlertResponse toResponse(PatientAlert alert) {
        Patient patient = alert.getAdmission().getPatient();
        return new PatientAlertResponse(
                alert.getId(),
                alert.getAdmission().getId(),
                patient.getId(),
                PersonNames.of(patient),
                BedLocation.of(alert.getAdmission().getBed()),
                alert.getCategory(),
                alert.getDescription(),
                alert.getSymptoms(),
                alert.getVitals(),
                alert.getActionsTaken(),
                alert.getNotes(),
                Boolean.TRUE.equals(alert.getUrgent()),
                alert.getStatus(),
                alert.getReportedAt(),
                PersonNames.of(alert.getReportedBy()),
                alert.getResponsibleDoctor().getId(),
                PersonNames.of(alert.getResponsibleDoctor().getEmployee()),
                alert.getEvents().stream()
                        .map(event -> new PatientAlertResponse.AlertEvent(event.getEventAt(),
                                PersonNames.of(event.getPerformedBy()), event.getStatus(), event.getDescription()))
                        .toList()
        );
    }
}
