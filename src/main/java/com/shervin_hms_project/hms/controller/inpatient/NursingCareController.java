package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.CareActivityResponse;
import com.shervin_hms_project.hms.dto.inpatient.CreateCareActivityRequest;
import com.shervin_hms_project.hms.dto.inpatient.CreateNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.NursingCarePlanResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskRecordResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingShiftListResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTasksRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveNursingCarePlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateNursingTaskStatusRequest;
import com.shervin_hms_project.hms.service.inpatient.NursingCareService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.time.LocalDate;
import java.util.List;

@RestController
@RequiredArgsConstructor
public class NursingCareController {

    private final NursingCareService nursingCareService;

    @PostMapping("/api/admissions/{admissionId}/nursing-care-plans")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'WRITE')")
    public ResponseEntity<NursingCarePlanResponse> createCarePlan(
            @PathVariable Long admissionId,
            @Valid @RequestBody SaveNursingCarePlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(nursingCareService.createCarePlan(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/nursing-care-plans")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public List<NursingCarePlanResponse> getCarePlans(@PathVariable Long admissionId) {
        return nursingCareService.getCarePlans(admissionId);
    }

    /** WRITE, not EDIT: doctors maintain care plans but do not carry out nursing tasks. */
    @PutMapping("/api/nursing-care-plans/{carePlanId}")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'WRITE')")
    public NursingCarePlanResponse updateCarePlan(
            @PathVariable Long carePlanId,
            @Valid @RequestBody SaveNursingCarePlanRequest request) {
        return nursingCareService.updateCarePlan(carePlanId, request);
    }

    @PostMapping("/api/admissions/{admissionId}/nursing-tasks")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'WRITE')")
    public ResponseEntity<NursingTaskResponse> createTask(
            @PathVariable Long admissionId,
            @Valid @RequestBody CreateNursingTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(nursingCareService.createTask(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/nursing-tasks")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public List<NursingTaskResponse> getTasks(@PathVariable Long admissionId) {
        return nursingCareService.getTasks(admissionId);
    }

    @GetMapping("/api/nursing-tasks")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public List<NursingTaskResponse> getTasksForActiveAdmissions(@RequestParam(required = false) Long nurseProfileId) {
        return nursingCareService.getTasksForActiveAdmissions(nurseProfileId);
    }

    @PatchMapping("/api/nursing-tasks/{taskId}/status")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'MANAGE')")
    public NursingTaskResponse updateTaskStatus(
            @PathVariable Long taskId,
            @Valid @RequestBody UpdateNursingTaskStatusRequest request) {
        return nursingCareService.updateTaskStatus(taskId, request);
    }

    /** What to print before a shift. The night shift is named by the day it starts. */
    @GetMapping("/api/nursing-tasks/shift-list")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public NursingShiftListResponse getShiftList(
            @RequestParam Long nurseProfileId,
            @RequestParam LocalDate date,
            @RequestParam String shift) {
        return nursingCareService.getShiftList(nurseProfileId, date, shift);
    }

    /** Records many due times at once. Either all are saved or none. */
    @PostMapping("/api/nursing-tasks/records")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'MANAGE')")
    public List<NursingTaskResponse> recordTasks(@Valid @RequestBody RecordNursingTasksRequest request) {
        return nursingCareService.recordTasks(request);
    }

    /** Says that one due time was done, or why it was not. The other times stay open. */
    @PostMapping("/api/nursing-tasks/{taskId}/records")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'MANAGE')")
    public ResponseEntity<NursingTaskResponse> recordTask(
            @PathVariable Long taskId,
            @Valid @RequestBody RecordNursingTaskRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(nursingCareService.recordTask(taskId, request));
    }

    @GetMapping("/api/nursing-tasks/{taskId}/records")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public List<NursingTaskRecordResponse> getTaskRecords(@PathVariable Long taskId) {
        return nursingCareService.getTaskRecords(taskId);
    }

    @PostMapping("/api/admissions/{admissionId}/care-activities")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'MANAGE')")
    public ResponseEntity<CareActivityResponse> addActivity(
            @PathVariable Long admissionId,
            @Valid @RequestBody CreateCareActivityRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(nursingCareService.addActivity(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/care-activities")
    @PreAuthorize("@rbac.can('NURSING_TASKS', 'VIEW')")
    public List<CareActivityResponse> getActivities(@PathVariable Long admissionId) {
        return nursingCareService.getActivities(admissionId);
    }
}
