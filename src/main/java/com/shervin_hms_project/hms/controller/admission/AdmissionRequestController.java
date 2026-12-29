package com.shervin_hms_project.hms.controller.admission;

import com.shervin_hms_project.hms.dto.admission.AdmissionRequestFilter;
import com.shervin_hms_project.hms.dto.admission.AdmissionRequestResponse;
import com.shervin_hms_project.hms.dto.admission.CancelAdmissionRequestRequest;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequestRequest;
import com.shervin_hms_project.hms.dto.admission.FreeBedsResponse;
import com.shervin_hms_project.hms.dto.admission.ReserveBedRequest;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.service.admission.AdmissionRequestService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.ModelAttribute;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/admission-requests")
@RequiredArgsConstructor
public class AdmissionRequestController {

    private final AdmissionRequestService admissionRequestService;

    @PostMapping
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'WRITE')")
    public ResponseEntity<AdmissionRequestResponse> create(
            @Valid @RequestBody CreateAdmissionRequestRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(admissionRequestService.create(request));
    }

    /** Accepting a request is admitting the patient, through POST /api/admissions. */
    @PostMapping("/{admissionRequestId}/reject")
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'MANAGE')")
    public AdmissionRequestResponse reject(@PathVariable Long admissionRequestId) {
        return admissionRequestService.reject(admissionRequestId);
    }

    @GetMapping
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'VIEW')")
    public PageResponse<AdmissionRequestResponse> search(
            @ModelAttribute AdmissionRequestFilter filter,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return admissionRequestService.search(filter, page, size);
    }

    /** For whoever assigns beds, even without access to Wards & beds. A bed held for requestId is included. */
    @GetMapping("/free-beds")
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'MANAGE') or @rbac.can('ADMISSIONS', 'WRITE')")
    public FreeBedsResponse freeBeds(@RequestParam(required = false) Long requestId) {
        return admissionRequestService.freeBeds(requestId);
    }

    @GetMapping("/{admissionRequestId}")
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'VIEW')")
    public AdmissionRequestResponse get(@PathVariable Long admissionRequestId) {
        return admissionRequestService.get(admissionRequestId);
    }

    @PutMapping("/{admissionRequestId}/reserved-bed")
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'MANAGE')")
    public AdmissionRequestResponse reserveBed(
            @PathVariable Long admissionRequestId,
            @Valid @RequestBody ReserveBedRequest request) {
        return admissionRequestService.reserveBed(admissionRequestId, request.bedId());
    }

    @PostMapping("/{admissionRequestId}/cancel")
    @PreAuthorize("@rbac.can('ADMISSION_REQUESTS', 'MANAGE')")
    public AdmissionRequestResponse cancel(
            @PathVariable Long admissionRequestId,
            @Valid @RequestBody CancelAdmissionRequestRequest request) {
        return admissionRequestService.cancel(admissionRequestId, request.reason());
    }
}
