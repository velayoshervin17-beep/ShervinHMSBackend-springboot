package com.shervin_hms_project.hms.controller.nursing;

import com.shervin_hms_project.hms.dto.nursing.MyShiftsResponse;
import com.shervin_hms_project.hms.dto.nursing.NurseDayRequest;
import com.shervin_hms_project.hms.dto.nursing.NurseScheduleRequest;
import com.shervin_hms_project.hms.dto.nursing.NurseWeekResponse;
import com.shervin_hms_project.hms.service.nursing.NurseScheduleService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;

@RestController
@RequiredArgsConstructor
public class NurseScheduleController {

    private final NurseScheduleService scheduleService;

    /** Seven days from the given one. */
    @GetMapping("/api/nurse-schedules")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public NurseWeekResponse getWeek(@RequestParam @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate from) {
        return scheduleService.getWeek(from);
    }

    @GetMapping("/api/nurse-schedules/mine")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'VIEW')")
    public MyShiftsResponse getMine() {
        return scheduleService.getMine();
    }

    @PostMapping("/api/nurses/{nurseProfileId}/schedules")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public ResponseEntity<NurseWeekResponse.WeeklySchedule> saveSchedule(
            @PathVariable Long nurseProfileId, @Valid @RequestBody NurseScheduleRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(scheduleService.saveSchedule(nurseProfileId, request));
    }

    @PutMapping("/api/nurses/{nurseProfileId}/days/{date}")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public void changeDay(@PathVariable Long nurseProfileId,
                          @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date,
                          @RequestBody NurseDayRequest request) {
        scheduleService.changeDay(nurseProfileId, date, request);
    }

    @DeleteMapping("/api/nurses/{nurseProfileId}/days/{date}")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public void clearDay(@PathVariable Long nurseProfileId,
                         @PathVariable @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        scheduleService.clearDay(nurseProfileId, date);
    }
}
