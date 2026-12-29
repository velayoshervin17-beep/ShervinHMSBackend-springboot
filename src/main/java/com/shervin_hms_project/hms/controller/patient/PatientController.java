package com.shervin_hms_project.hms.controller.patient;

import com.shervin_hms_project.hms.dto.patient.PatientPageResponse;
import com.shervin_hms_project.hms.dto.patient.PatientResponse;
import com.shervin_hms_project.hms.dto.patient.RegisterPatientRequest;
import com.shervin_hms_project.hms.dto.patient.UpdatePatientRequest;
import com.shervin_hms_project.hms.service.patient.PatientService;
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
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/patients")
@RequiredArgsConstructor
public class PatientController {

    private final PatientService patientService;

    @PostMapping
    @PreAuthorize("@rbac.can('PATIENTS', 'WRITE')")
    public ResponseEntity<PatientResponse> register(@Valid @RequestBody RegisterPatientRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(patientService.register(request));
    }

    @PutMapping("/{patientId}")
    @PreAuthorize("@rbac.can('PATIENTS', 'WRITE')")
    public PatientResponse update(@PathVariable Long patientId, @Valid @RequestBody UpdatePatientRequest request) {
        return patientService.update(patientId, request);
    }

    @GetMapping("/{patientId}")
    @PreAuthorize("@rbac.can('PATIENTS', 'VIEW')")
    public PatientResponse get(@PathVariable Long patientId) {
        return patientService.get(patientId);
    }

    @GetMapping
    @PreAuthorize("@rbac.can('PATIENTS', 'VIEW')")
    public PatientPageResponse search(
            @RequestParam(required = false) String q,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return patientService.search(q, page, size);
    }
}
