package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanItemRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanItemResponse;
import com.shervin_hms_project.hms.service.inpatient.TreatmentPlanItemService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequiredArgsConstructor
public class TreatmentPlanItemController {

    private final TreatmentPlanItemService treatmentPlanItemService;

    @PostMapping("/api/admissions/{admissionId}/treatment-plan-items")
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'WRITE')")
    public ResponseEntity<TreatmentPlanItemResponse> create(
            @PathVariable Long admissionId,
            @Valid @RequestBody SaveTreatmentPlanItemRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(treatmentPlanItemService.create(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/treatment-plan-items")
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'VIEW')")
    public List<TreatmentPlanItemResponse> getByAdmission(@PathVariable Long admissionId) {
        return treatmentPlanItemService.getByAdmission(admissionId);
    }

    @PutMapping("/api/treatment-plan-items/{itemId}")
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'WRITE')")
    public TreatmentPlanItemResponse update(
            @PathVariable Long itemId,
            @Valid @RequestBody SaveTreatmentPlanItemRequest request) {
        return treatmentPlanItemService.update(itemId, request);
    }

    @PostMapping("/api/treatment-plan-items/{itemId}/nursing-task")
    @PreAuthorize("@rbac.can('TREATMENT_PLANS', 'WRITE')")
    public TreatmentPlanItemResponse addToNursingTasks(@PathVariable Long itemId) {
        return treatmentPlanItemService.addToNursingTasks(itemId);
    }
}
