package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.dto.scheduling.CreatePhysicianScheduleRequest;
import com.shervin_hms_project.hms.dto.scheduling.PhysicianScheduleResponse;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.PhysicianSchedule;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.PhysicianScheduleRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.Collections;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class PhysicianScheduleServiceImpl implements PhysicianScheduleService {

    private static final Set<String> ALLOWED_DAYS = Set.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final DoctorProfileRepository doctorProfileRepository;
    private final PhysicianScheduleRepository physicianScheduleRepository;
    private final AuditService auditService;

    @Override
    @Transactional
    public PhysicianScheduleResponse createSchedule(Long doctorProfileId, CreatePhysicianScheduleRequest request) {
        DoctorProfile doctor = doctorProfileRepository.findById(doctorProfileId)
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found"));
        return save(PhysicianSchedule.builder().doctorProfile(doctor).build(), request, "CREATE_PHYSICIAN_SCHEDULE", "Created");
    }

    @Override
    @Transactional
    public PhysicianScheduleResponse updateSchedule(
            Long doctorProfileId, Long scheduleId, CreatePhysicianScheduleRequest request) {
        PhysicianSchedule schedule = physicianScheduleRepository.findById(scheduleId)
                .filter(found -> found.getDoctorProfile().getId().equals(doctorProfileId))
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Schedule not found"));
        return save(schedule, request, "UPDATE_PHYSICIAN_SCHEDULE", "Updated");
    }

    @Override
    @Transactional(readOnly = true)
    public List<PhysicianScheduleResponse> getSchedules(Long doctorProfileId) {
        return physicianScheduleRepository.findByDoctorProfileIdOrderByStartTimeAscIdAsc(doctorProfileId).stream()
                .map(this::toResponse)
                .toList();
    }

    private PhysicianScheduleResponse save(
            PhysicianSchedule schedule, CreatePhysicianScheduleRequest request, String action, String verb) {
        Long doctorProfileId = schedule.getDoctorProfile().getId();
        Set<String> days = normalizeDays(request.days());
        if (!request.endTime().isAfter(request.startTime())) {
            throw new HmsDomainException(BAD_REQUEST, "endTime must be after startTime");
        }
        boolean active = request.active() == null || request.active();
        if (active && overlapsAnother(schedule.getId(), doctorProfileId, days, request)) {
            throw new HmsDomainException(CONFLICT, "The doctor already has a schedule at these times on one of these days");
        }
        schedule.setDays(days);
        schedule.setStartTime(request.startTime());
        schedule.setEndTime(request.endTime());
        schedule.setSlotMinutes(request.slotMinutes());
        schedule.setRoom(request.room());
        schedule.setActive(active);
        PhysicianSchedule saved = physicianScheduleRepository.save(schedule);
        auditService.log(AuditLogRequest.builder()
                .module("SCHEDULING")
                .action(action)
                .entityType("PHYSICIAN_SCHEDULE")
                .entityId(saved.getId())
                .description(verb + " physician schedule for doctor profile " + doctorProfileId)
                .newValues(Map.of(
                        "doctorProfileId", doctorProfileId,
                        "days", days,
                        "startTime", request.startTime().toString(),
                        "endTime", request.endTime().toString(),
                        "slotMinutes", request.slotMinutes(),
                        "active", active))
                .build());
        return toResponse(saved);
    }

    private boolean overlapsAnother(
            Long scheduleId, Long doctorProfileId, Set<String> days, CreatePhysicianScheduleRequest request) {
        return physicianScheduleRepository.findByDoctorProfileIdOrderByStartTimeAscIdAsc(doctorProfileId).stream()
                .filter(other -> Boolean.TRUE.equals(other.getActive()) && !other.getId().equals(scheduleId))
                .filter(other -> !Collections.disjoint(other.getDays(), days))
                .anyMatch(other -> request.startTime().isBefore(other.getEndTime())
                        && request.endTime().isAfter(other.getStartTime()));
    }

    private Set<String> normalizeDays(Set<String> days) {
        if (days == null || days.isEmpty()) {
            throw new HmsDomainException(BAD_REQUEST, "At least one schedule day is required");
        }
        Set<String> normalized = new TreeSet<>();
        for (String day : days) {
            if (day == null || day.isBlank()) {
                throw new HmsDomainException(BAD_REQUEST, "Schedule day must not be blank");
            }
            String trimmed = day.trim().toUpperCase(Locale.ROOT);
            String code = trimmed.length() > 3 ? trimmed.substring(0, 3) : trimmed;
            if (!ALLOWED_DAYS.contains(code)) {
                throw new HmsDomainException(BAD_REQUEST, "Invalid schedule day: " + day);
            }
            normalized.add(code);
        }
        return normalized;
    }

    private PhysicianScheduleResponse toResponse(PhysicianSchedule schedule) {
        return new PhysicianScheduleResponse(
                schedule.getId(),
                schedule.getDoctorProfile().getId(),
                new TreeSet<>(schedule.getDays()),
                schedule.getStartTime(),
                schedule.getEndTime(),
                schedule.getSlotMinutes(),
                schedule.getRoom(),
                Boolean.TRUE.equals(schedule.getActive())
        );
    }
}
