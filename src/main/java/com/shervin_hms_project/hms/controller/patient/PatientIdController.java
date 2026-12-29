package com.shervin_hms_project.hms.controller.patient;

import com.shervin_hms_project.hms.dto.patient.CheckPatientIdRequest;
import com.shervin_hms_project.hms.dto.patient.PatientIdNumberResponse;
import com.shervin_hms_project.hms.dto.patient.PatientIdTypeResponse;
import com.shervin_hms_project.hms.dto.patient.PatientIdsResponse;
import com.shervin_hms_project.hms.dto.patient.SameIdPatientResponse;
import com.shervin_hms_project.hms.dto.patient.SavePatientIdRequest;
import com.shervin_hms_project.hms.service.patient.PatientIdService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.DeleteMapping;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.util.List;

@RestController
@RequestMapping("/api")
@RequiredArgsConstructor
public class PatientIdController {

    private final PatientIdService patientIdService;

    @GetMapping("/patient-id-types")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'VIEW')")
    public List<PatientIdTypeResponse> getTypes() {
        return patientIdService.getTypes();
    }

    /** A POST, so the number is not in an address that ends up in logs. */
    @PostMapping("/patient-ids/same")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'WRITE')")
    public List<SameIdPatientResponse> findSame(@Valid @RequestBody CheckPatientIdRequest request) {
        return patientIdService.findSame(request);
    }

    @GetMapping("/patients/{patientId}/ids")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'VIEW')")
    public PatientIdsResponse get(@PathVariable Long patientId) {
        return patientIdService.get(patientId);
    }

    @PutMapping("/patients/{patientId}/ids/{slot}")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'WRITE')")
    public PatientIdsResponse save(@PathVariable Long patientId, @PathVariable int slot, @Valid @RequestBody SavePatientIdRequest request) {
        return patientIdService.save(patientId, slot, request);
    }

    @DeleteMapping("/patients/{patientId}/ids/{slot}")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'WRITE')")
    public PatientIdsResponse remove(@PathVariable Long patientId, @PathVariable int slot) {
        return patientIdService.remove(patientId, slot);
    }

    /** A POST, because showing the full number is written to the audit log. */
    @PostMapping("/patients/{patientId}/ids/{slot}/number")
    @PreAuthorize("@rbac.can('PATIENT_IDS', 'VIEW')")
    public PatientIdNumberResponse showNumber(@PathVariable Long patientId, @PathVariable int slot) {
        return patientIdService.showNumber(patientId, slot);
    }
}
