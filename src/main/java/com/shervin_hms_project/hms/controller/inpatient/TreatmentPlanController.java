package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanResponse;
import com.shervin_hms_project.hms.service.inpatient.TreatmentPlanService;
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
@RequestMapping("/api/admissions/{admissionId}/treatment-plans")
@RequiredArgsConstructor
public class TreatmentPlanController {

    private final TreatmentPlanService treatmentPlanService;

    @PostMapping
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'WRITE')")
    public ResponseEntity<TreatmentPlanResponse> save(
            @PathVariable Long admissionId,
            @Valid @RequestBody SaveTreatmentPlanRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(treatmentPlanService.save(admissionId, request));
    }

    @GetMapping
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'VIEW')")
    public List<TreatmentPlanResponse> getVersions(@PathVariable Long admissionId) {
        return treatmentPlanService.getVersions(admissionId);
    }
}
