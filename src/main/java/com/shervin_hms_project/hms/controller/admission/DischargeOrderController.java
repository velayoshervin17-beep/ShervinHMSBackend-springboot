package com.shervin_hms_project.hms.controller.admission;

import com.shervin_hms_project.hms.dto.admission.DischargeOrderResponse;
import com.shervin_hms_project.hms.dto.admission.RequestDischargeRequest;
import com.shervin_hms_project.hms.dto.admission.UpdateDischargeChecklistRequest;
import com.shervin_hms_project.hms.service.admission.DischargeOrderService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

/** The doctor requests a discharge here; admission staff approve it through POST /api/admissions/{id}/discharge. */
@RestController
@RequestMapping("/api/admissions/{admissionId}/discharge-order")
@RequiredArgsConstructor
public class DischargeOrderController {

    private final DischargeOrderService dischargeOrderService;

    @GetMapping
    @PreAuthorize("@rbac.can('DISCHARGES', 'VIEW')")
    public DischargeOrderResponse get(@PathVariable Long admissionId) {
        return dischargeOrderService.get(admissionId);
    }

    @PutMapping
    @PreAuthorize("@rbac.can('DISCHARGES', 'WRITE')")
    public DischargeOrderResponse request(
            @PathVariable Long admissionId,
            @Valid @RequestBody RequestDischargeRequest request) {
        return dischargeOrderService.request(admissionId, request);
    }

    @PatchMapping("/checklist")
    @PreAuthorize("@rbac.can('DISCHARGES', 'MANAGE')")
    public DischargeOrderResponse updateChecklist(
            @PathVariable Long admissionId,
            @Valid @RequestBody UpdateDischargeChecklistRequest request) {
        return dischargeOrderService.updateChecklist(admissionId, request);
    }
}
