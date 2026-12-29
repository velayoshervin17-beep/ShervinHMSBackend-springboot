package com.shervin_hms_project.hms.controller.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.MarResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationAdministrationResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationOrderResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordMedicationAdministrationRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveMedicationOrderRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateMedicationOrderStatusRequest;
import com.shervin_hms_project.hms.service.inpatient.MedicationService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.format.annotation.DateTimeFormat;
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
public class MedicationController {

    private final MedicationService medicationService;

    @PostMapping("/api/admissions/{admissionId}/medication-orders")
    @PreAuthorize("@rbac.can('MEDICATION_ORDERS', 'WRITE')")
    public ResponseEntity<MedicationOrderResponse> createOrder(
            @PathVariable Long admissionId,
            @Valid @RequestBody SaveMedicationOrderRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(medicationService.createOrder(admissionId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/medication-orders")
    @PreAuthorize("@rbac.can('MEDICATION_ORDERS', 'VIEW')")
    public List<MedicationOrderResponse> getOrders(@PathVariable Long admissionId) {
        return medicationService.getOrders(admissionId);
    }

    @PutMapping("/api/medication-orders/{orderId}")
    @PreAuthorize("@rbac.can('MEDICATION_ORDERS', 'WRITE')")
    public MedicationOrderResponse updateOrder(
            @PathVariable Long orderId,
            @Valid @RequestBody SaveMedicationOrderRequest request) {
        return medicationService.updateOrder(orderId, request);
    }

    @PatchMapping("/api/medication-orders/{orderId}/status")
    @PreAuthorize("@rbac.can('MEDICATION_ORDERS', 'WRITE')")
    public MedicationOrderResponse updateOrderStatus(
            @PathVariable Long orderId,
            @Valid @RequestBody UpdateMedicationOrderStatusRequest request) {
        return medicationService.updateOrderStatus(orderId, request);
    }

    @PostMapping("/api/medication-orders/{orderId}/administrations")
    @PreAuthorize("@rbac.can('MEDICATION_ADMINISTRATION', 'WRITE')")
    public ResponseEntity<MedicationAdministrationResponse> recordAdministration(
            @PathVariable Long orderId,
            @Valid @RequestBody RecordMedicationAdministrationRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED)
                .body(medicationService.recordAdministration(orderId, request));
    }

    @GetMapping("/api/admissions/{admissionId}/medication-administrations")
    @PreAuthorize("@rbac.can('MEDICATION_ADMINISTRATION', 'VIEW')")
    public List<MedicationAdministrationResponse> getAdministrationHistory(@PathVariable Long admissionId) {
        return medicationService.getAdministrationHistory(admissionId);
    }

    @GetMapping("/api/admissions/{admissionId}/mar")
    @PreAuthorize("@rbac.can('MEDICATION_ADMINISTRATION', 'VIEW')")
    public MarResponse getMar(
            @PathVariable Long admissionId,
            @RequestParam(required = false) @DateTimeFormat(iso = DateTimeFormat.ISO.DATE) LocalDate date) {
        return medicationService.getMar(admissionId, date);
    }
}
