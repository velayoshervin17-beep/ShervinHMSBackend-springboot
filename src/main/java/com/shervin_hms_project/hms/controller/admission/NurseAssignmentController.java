package com.shervin_hms_project.hms.controller.admission;

import com.shervin_hms_project.hms.dto.admission.AssignNurseRequest;
import com.shervin_hms_project.hms.dto.admission.NurseAssignmentResponse;
import com.shervin_hms_project.hms.service.admission.NurseAssignmentService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping
@RequiredArgsConstructor
public class NurseAssignmentController {

    private final NurseAssignmentService nurseAssignmentService;

    @PostMapping("/api/admissions/{admissionId}/nurses")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public ResponseEntity<NurseAssignmentResponse> assign(
            @PathVariable Long admissionId,
            @Valid @RequestBody AssignNurseRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(nurseAssignmentService.assign(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/nurses")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'VIEW')")
    public List<NurseAssignmentResponse> getByAdmission(
            @PathVariable Long admissionId,
            @RequestParam(defaultValue = "false") boolean includeEnded) {
        return nurseAssignmentService.getByAdmission(admissionId, includeEnded);
    }

    @PostMapping("/api/nurse-assignments/{assignmentId}/end")
    @PreAuthorize("@rbac.can('NURSE_ASSIGNMENTS', 'WRITE')")
    public NurseAssignmentResponse endAssignment(@PathVariable Long assignmentId) {
        return nurseAssignmentService.endAssignment(assignmentId);
    }
}
