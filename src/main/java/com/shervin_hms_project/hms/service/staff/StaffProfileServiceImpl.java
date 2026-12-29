package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.staff.CreateDoctorProfileRequest;
import com.shervin_hms_project.hms.dto.staff.CreateNurseProfileRequest;
import com.shervin_hms_project.hms.dto.staff.DoctorProfileResponse;
import com.shervin_hms_project.hms.dto.staff.NurseProfileResponse;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.EmployeeRole;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.EmployeeRoleRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.util.StaffRoleCatalog;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.LinkedHashMap;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class StaffProfileServiceImpl implements StaffProfileService {

    private final EmployeeRepository employeeRepository;
    private final EmployeeRoleRepository employeeRoleRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final UserRepository userRepository;
    private final AuditService auditService;

    @Override
    @Transactional
    public DoctorProfileResponse createDoctorProfile(Long employeeId, CreateDoctorProfileRequest request) {
        requireEmployeeRole(employeeId, StaffRoleCatalog.DOCTOR);
        if (doctorProfileRepository.existsByEmployeeId(employeeId)) {
            throw new HmsDomainException(CONFLICT, "Doctor profile already exists for employee " + employeeId);
        }

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Employee not found"));

        DoctorProfile saved = doctorProfileRepository.save(DoctorProfile.builder()
                .employee(employee)
                .specialty(request.specialty())
                .licenseNo(request.licenseNo())
                .prcNo(request.prcNo())
                .room(request.room())
                .active(canSignIn(employeeId))
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action("CREATE_DOCTOR_PROFILE")
                .entityType("DOCTOR_PROFILE")
                .entityId(saved.getId())
                .description("Created doctor profile for employee " + employeeId)
                .newValues(Map.of("employeeId", employeeId))
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional
    public NurseProfileResponse createNurseProfile(Long employeeId, CreateNurseProfileRequest request) {
        requireEmployeeRole(employeeId, StaffRoleCatalog.NURSE);
        if (nurseProfileRepository.existsByEmployeeId(employeeId)) {
            throw new HmsDomainException(CONFLICT, "Nurse profile already exists for employee " + employeeId);
        }

        Employee employee = employeeRepository.findById(employeeId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Employee not found"));

        NurseProfile saved = nurseProfileRepository.save(NurseProfile.builder()
                .employee(employee)
                .licenseNo(request.licenseNo())
                .active(canSignIn(employeeId))
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action("CREATE_NURSE_PROFILE")
                .entityType("NURSE_PROFILE")
                .entityId(saved.getId())
                .description("Created nurse profile for employee " + employeeId)
                .newValues(Map.of("employeeId", employeeId))
                .build());

        return toResponse(saved);
    }

    @Override
    @Transactional
    public DoctorProfileResponse updateDoctorProfile(Long employeeId, CreateDoctorProfileRequest request) {
        requireEmployeeRole(employeeId, StaffRoleCatalog.DOCTOR);
        DoctorProfile profile = doctorProfileRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Doctor profile not found"));
        Map<String, Object> oldValues = snapshot(profile);
        profile.setLicenseNo(request.licenseNo().trim());
        profile.setSpecialty(request.specialty().trim());
        profile.setPrcNo(TextValues.trimToNull(request.prcNo()));
        profile.setRoom(TextValues.trimToNull(request.room()));
        DoctorProfile saved = doctorProfileRepository.save(profile);
        if (oldValues.equals(snapshot(saved))) {
            return toResponse(saved);
        }
        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action("UPDATE_DOCTOR_PROFILE")
                .entityType("DOCTOR_PROFILE")
                .entityId(saved.getId())
                .description("Updated doctor profile for employee " + employeeId)
                .oldValues(oldValues)
                .newValues(snapshot(saved))
                .build());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public NurseProfileResponse updateNurseProfile(Long employeeId, CreateNurseProfileRequest request) {
        requireEmployeeRole(employeeId, StaffRoleCatalog.NURSE);
        NurseProfile profile = nurseProfileRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Nurse profile not found"));
        Map<String, Object> oldValues = snapshot(profile);
        profile.setLicenseNo(request.licenseNo().trim());
        NurseProfile saved = nurseProfileRepository.save(profile);
        if (oldValues.equals(snapshot(saved))) {
            return toResponse(saved);
        }
        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action("UPDATE_NURSE_PROFILE")
                .entityType("NURSE_PROFILE")
                .entityId(saved.getId())
                .description("Updated nurse profile for employee " + employeeId)
                .oldValues(oldValues)
                .newValues(snapshot(saved))
                .build());
        return toResponse(saved);
    }

    @Override
    @Transactional
    public void syncActive(Long employeeId, Role role, boolean accountActive) {
        doctorProfileRepository.findByEmployeeId(employeeId).ifPresent(profile ->
                profile.setActive(accountActive && StaffRoleCatalog.DOCTOR.equalsIgnoreCase(role.getName())));
        nurseProfileRepository.findByEmployeeId(employeeId).ifPresent(profile ->
                profile.setActive(accountActive && StaffRoleCatalog.NURSE.equalsIgnoreCase(role.getName())));
    }

    private boolean canSignIn(Long employeeId) {
        return userRepository.findByEmployeeId(employeeId).map(User::getIsActive).orElse(true);
    }

    private Map<String, Object> snapshot(DoctorProfile profile) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("specialty", profile.getSpecialty());
        values.put("licenseNo", profile.getLicenseNo());
        values.put("prcNo", profile.getPrcNo());
        values.put("room", profile.getRoom());
        return values;
    }

    private Map<String, Object> snapshot(NurseProfile profile) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("licenseNo", profile.getLicenseNo());
        return values;
    }

    private void requireEmployeeRole(Long employeeId, String expectedRole) {
        EmployeeRole assignment = employeeRoleRepository.findByEmployeeId(employeeId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST,
                        "Employee has no role assignment; assign a role before creating a profile"));

        String actualRole = assignment.getRole() == null ? null : assignment.getRole().getName();
        if (actualRole == null || !expectedRole.equalsIgnoreCase(actualRole)) {
            throw new HmsDomainException(BAD_REQUEST,
                    "Employee role must be " + expectedRole + " but was " + actualRole);
        }
    }

    static DoctorProfileResponse toResponse(DoctorProfile profile) {
        return profile == null ? null : new DoctorProfileResponse(
                profile.getId(),
                profile.getEmployee().getId(),
                profile.getSpecialty(),
                profile.getLicenseNo(),
                profile.getPrcNo(),
                profile.getRoom(),
                Boolean.TRUE.equals(profile.getActive())
        );
    }

    static NurseProfileResponse toResponse(NurseProfile profile) {
        return profile == null ? null : new NurseProfileResponse(
                profile.getId(),
                profile.getEmployee().getId(),
                profile.getLicenseNo(),
                Boolean.TRUE.equals(profile.getActive())
        );
    }
}
