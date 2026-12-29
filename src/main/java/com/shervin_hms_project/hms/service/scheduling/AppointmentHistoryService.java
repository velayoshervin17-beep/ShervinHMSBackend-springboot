package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.audit.AuditLog;
import com.shervin_hms_project.hms.audit.AuditLogRepository;
import com.shervin_hms_project.hms.dto.scheduling.AppointmentHistoryResponse;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.function.Function;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.NOT_FOUND;

/** Reads who did what to an appointment, and when, from the audit records. Nothing else of those records is shown. */
@Service
@RequiredArgsConstructor
public class AppointmentHistoryService {

    private static final Map<String, String> EVENTS = Map.of(
            "BOOK_APPOINTMENT", "BOOKED",
            "EDIT_APPOINTMENT", "EDITED",
            "LINK_PATIENT", "LINKED",
            "RESCHEDULE_APPOINTMENT", "RESCHEDULED");
    private static final String STATUS_CHANGE = "CHANGE_APPOINTMENT_STATUS";

    private final AppointmentRepository appointmentRepository;
    private final AuditLogRepository auditLogRepository;
    private final UserRepository userRepository;

    /** The latest first. */
    @Transactional(readOnly = true)
    public List<AppointmentHistoryResponse> getHistory(Long appointmentId) {
        if (!appointmentRepository.existsById(appointmentId)) {
            throw new HmsDomainException(NOT_FOUND, "Appointment not found");
        }
        List<AuditLog> logs = auditLogRepository.findByEntityTypeAndEntityIdAndStatusOrderByIdDesc(
                "APPOINTMENT", appointmentId, "SUCCESS");
        Map<Long, User> users = userRepository.findAllById(
                        logs.stream().map(AuditLog::getUserId).filter(Objects::nonNull).distinct().toList()).stream()
                .collect(Collectors.toMap(User::getId, Function.identity()));
        return logs.stream()
                .filter(log -> eventOf(log) != null)
                .map(log -> new AppointmentHistoryResponse(eventOf(log),
                        PersonNames.of(log.getUserId() == null ? null : users.get(log.getUserId())), log.getCreatedAt()))
                .toList();
    }

    private static String eventOf(AuditLog log) {
        return STATUS_CHANGE.equals(log.getAction())
                ? Objects.toString(log.getNewValues().get("status"), null)
                : EVENTS.get(log.getAction());
    }
}
