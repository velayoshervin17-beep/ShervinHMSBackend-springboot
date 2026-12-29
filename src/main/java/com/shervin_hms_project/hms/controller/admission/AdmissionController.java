package com.shervin_hms_project.hms.controller.admission;

import com.shervin_hms_project.hms.dto.admission.AdmissionFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionResponse;
import com.shervin_hms_project.hms.dto.admission.BedAssignmentResponse;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.DischargeAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.TransferAdmissionRequest;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.service.admission.AdmissionService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admissions")
@RequiredArgsConstructor
public class AdmissionController {

    private final AdmissionService admissionService;

    @PostMapping
    @PreAuthorize("@rbac.can('ADMISSIONS', 'WRITE')")
    public ResponseEntity<AdmissionResponse> create(@Valid @RequestBody CreateAdmissionRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(admissionService.create(request));
    }

    @GetMapping("/{admissionId}")
    @PreAuthorize("@rbac.can('ADMISSIONS', 'VIEW')")
    public AdmissionResponse get(@PathVariable Long admissionId) {
        return admissionService.get(admissionId);
    }

    @GetMapping
    @PreAuthorize("@rbac.can('ADMISSIONS', 'VIEW')")
    public PageResponse<AdmissionResponse> search(
            @ModelAttribute AdmissionFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admissionService.search(filter, page, size);
    }

    @GetMapping("/{admissionId}/beds")
    @PreAuthorize("@rbac.can('ADMISSIONS', 'VIEW')")
    public List<BedAssignmentResponse> getBedHistory(@PathVariable Long admissionId) {
        return admissionService.getBedHistory(admissionId);
    }

    @PostMapping("/{admissionId}/transfer")
    @PreAuthorize("@rbac.can('ADMISSIONS', 'WRITE')")
    public AdmissionResponse transfer(
            @PathVariable Long admissionId,
            @Valid @RequestBody TransferAdmissionRequest request) {
        return admissionService.transfer(admissionId, request);
    }

    /** Admission staff approve the discharge the doctor requested. */
    @PostMapping("/{admissionId}/discharge")
    @PreAuthorize("@rbac.can('DISCHARGES', 'MANAGE')")
    public AdmissionResponse discharge(
            @PathVariable Long admissionId,
            @Valid @RequestBody DischargeAdmissionRequest request) {
        return admissionService.discharge(admissionId, request);
    }
}
