package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.staff.CreateEmployeeRequest;
import com.shervin_hms_project.hms.dto.staff.EmployeeResponse;
import com.shervin_hms_project.hms.dto.staff.UpdateEmployeeRequest;

public interface EmployeeService {

    EmployeeResponse createEmployee(CreateEmployeeRequest request);

    EmployeeResponse getEmployee(Long employeeId);

    PageResponse<EmployeeResponse> search(String q, Long roleId, int page, int size);

    EmployeeResponse updateEmployee(Long employeeId, UpdateEmployeeRequest request);

    /** Changes the role of the employee and of their account together. */
    EmployeeResponse changeRole(Long employeeId, Long roleId);

    /** Fails when this is a super admin and the signed-in user is not. */
    void requireChangeable(Long employeeId);
}
