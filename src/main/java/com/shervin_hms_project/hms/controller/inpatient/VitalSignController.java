package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.inpatient.VitalSignResponse;
import com.shervin_hms_project.hms.service.inpatient.VitalSignService;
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
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api/admissions/{admissionId}/vital-signs")
@RequiredArgsConstructor
public class VitalSignController {

    private final VitalSignService vitalSignService;

    @PostMapping
    @PreAuthorize("@rbac.can('VITAL_SIGNS', 'WRITE')")
    public ResponseEntity<VitalSignResponse> record(
            @PathVariable Long admissionId,
            @Valid @RequestBody RecordVitalSignRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(vitalSignService.record(admissionId, request));
    }

    @GetMapping
    @PreAuthorize("@rbac.can('VITAL_SIGNS', 'VIEW')")
    public List<VitalSignResponse> getHistory(@PathVariable Long admissionId) {
        return vitalSignService.getHistory(admissionId);
    }

    @GetMapping("/latest")
    @PreAuthorize("@rbac.can('VITAL_SIGNS', 'VIEW')")
    public VitalSignResponse getLatest(@PathVariable Long admissionId) {
        return vitalSignService.getLatest(admissionId);
    }
}
