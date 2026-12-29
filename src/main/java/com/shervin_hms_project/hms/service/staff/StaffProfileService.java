package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.dto.staff.CreateDoctorProfileRequest;
import com.shervin_hms_project.hms.dto.staff.CreateNurseProfileRequest;
import com.shervin_hms_project.hms.dto.staff.DoctorProfileResponse;
import com.shervin_hms_project.hms.dto.staff.NurseProfileResponse;
import com.shervin_hms_project.hms.entity.Role;

public interface StaffProfileService {

    DoctorProfileResponse createDoctorProfile(Long employeeId, CreateDoctorProfileRequest request);

    DoctorProfileResponse updateDoctorProfile(Long employeeId, CreateDoctorProfileRequest request);

    NurseProfileResponse createNurseProfile(Long employeeId, CreateNurseProfileRequest request);

    NurseProfileResponse updateNurseProfile(Long employeeId, CreateNurseProfileRequest request);

    /** Someone who cannot sign in, or no longer has the role, is not offered for new patients or appointments. */
    void syncActive(Long employeeId, Role role, boolean accountActive);
}
