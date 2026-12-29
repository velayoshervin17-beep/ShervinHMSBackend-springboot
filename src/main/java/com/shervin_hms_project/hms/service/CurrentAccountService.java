package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.dto.auth.CurrentUserResponse;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.service.document.EmployeePhotos;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

@Service
@RequiredArgsConstructor
public class CurrentAccountService {

    private final CurrentUserService currentUserService;
    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final RbacResponseMapper rbacResponseMapper;
    private final EmployeePhotos employeePhotos;

    @Transactional(readOnly = true)
    public CurrentUserResponse get() {
        User user = currentUserService.requireUser();
        Employee employee = user.getEmployee();
        return new CurrentUserResponse(
                user.getId(),
                user.getEmail(),
                employee == null ? null : employee.getFirstName(),
                employee == null ? null : employee.getLastName(),
                employee == null ? null : employee.getMiddleName(),
                employee == null ? null : employee.getMiddleInitial(),
                employee == null ? null : employee.getSuffix(),
                PersonNames.of(user),
                employee == null ? null : employee.getId(),
                employee == null ? null : doctorProfileId(employee.getId()),
                employee == null ? null : nurseProfileId(employee.getId()),
                Boolean.TRUE.equals(user.getMustChangePassword()),
                rbacResponseMapper.toRoleDto(user.getRole()),
                employee == null ? null : employeePhotos.url(employee.getId()));
    }

    private Long doctorProfileId(Long employeeId) {
        return doctorProfileRepository.findByEmployeeId(employeeId)
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .map(DoctorProfile::getId)
                .orElse(null);
    }

    private Long nurseProfileId(Long employeeId) {
        return nurseProfileRepository.findByEmployeeId(employeeId)
                .filter(profile -> Boolean.TRUE.equals(profile.getActive()))
                .map(NurseProfile::getId)
                .orElse(null);
    }
}
