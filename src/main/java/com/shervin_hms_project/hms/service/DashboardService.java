package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.dto.common.DashboardResponse;
import com.shervin_hms_project.hms.dto.ward.WardResponse;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.PatientAlertStatus;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.AdmissionRequestRepository;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.PatientAlertRepository;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.ward.WardService;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;

@Service
@RequiredArgsConstructor
public class DashboardService {

    private final AdmissionRepository admissionRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final AppointmentRepository appointmentRepository;
    private final PatientAlertRepository patientAlertRepository;
    private final WardService wardService;
    private final RbacPermissionEvaluator rbac;

    @Transactional(readOnly = true)
    public DashboardResponse get() {
        List<WardResponse> wards = canView("WARDS_BEDS")
                ? wardService.getWards().stream().filter(WardResponse::active).toList()
                : null;
        return new DashboardResponse(
                canView("ADMISSIONS") ? admissionRepository.countByStatus(AdmissionStatus.ADMITTED) : null,
                wards == null ? null : wards.stream().mapToInt(WardResponse::occupied).sum(),
                wards == null ? null : wards.stream().mapToInt(WardResponse::beds).sum(),
                canView("APPOINTMENTS") ? appointmentRepository.countByDateAndStatusNotIn(LocalDate.now(),
                        List.of(AppointmentStatus.CANCELLED)) : null,
                canView("ADMISSION_REQUESTS") ? admissionRequestRepository.countByStatusIn(
                        List.of(AdmissionRequestStatus.REQUESTED)) : null,
                canView("PATIENT_ALERTS") ? patientAlertRepository.countByStatusNot(PatientAlertStatus.RESOLVED) : null);
    }

    private boolean canView(String module) {
        return rbac.can(module, "VIEW");
    }
}
