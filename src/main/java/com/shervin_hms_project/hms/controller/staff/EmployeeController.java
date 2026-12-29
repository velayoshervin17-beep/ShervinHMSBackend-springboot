package com.shervin_hms_project.hms.controller.staff;

import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.staff.ChangeEmployeeRoleRequest;
import com.shervin_hms_project.hms.dto.staff.CreateEmployeeRequest;
import com.shervin_hms_project.hms.dto.staff.EmployeeResponse;
import com.shervin_hms_project.hms.dto.staff.UpdateEmployeeRequest;
import com.shervin_hms_project.hms.service.staff.EmployeeService;
import jakarta.validation.Valid;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.http.ResponseEntity;
import org.springframework.security.access.prepost.PreAuthorize;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PatchMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.PutMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/employees")
@RequiredArgsConstructor
public class EmployeeController {

    private final EmployeeService employeeService;

    @PostMapping
    @PreAuthorize("@rbac.can('EMPLOYEES', 'WRITE')")
    public ResponseEntity<EmployeeResponse> createEmployee(@Valid @RequestBody CreateEmployeeRequest request) {
        return ResponseEntity.status(HttpStatus.CREATED).body(employeeService.createEmployee(request));
    }

    @GetMapping("/{employeeId}")
    @PreAuthorize("@rbac.can('EMPLOYEES', 'VIEW')")
    public EmployeeResponse getEmployee(@PathVariable Long employeeId) {
        return employeeService.getEmployee(employeeId);
    }

    @GetMapping
    @PreAuthorize("@rbac.can('EMPLOYEES', 'VIEW')")
    public PageResponse<EmployeeResponse> search(
            @RequestParam(required = false) String q,
            @RequestParam(required = false) Long roleId,
            @RequestParam(defaultValue = "0") int page,
            @RequestParam(defaultValue = "50") int size) {
        return employeeService.search(q, roleId, page, size);
    }

    @PutMapping("/{employeeId}")
    @PreAuthorize("@rbac.can('EMPLOYEES', 'WRITE')")
    public EmployeeResponse updateEmployee(@PathVariable Long employeeId, @Valid @RequestBody UpdateEmployeeRequest request) {
        return employeeService.updateEmployee(employeeId, request);
    }

    /** A role decides what the person may do in the whole system, so EDIT is not enough. */
    @PatchMapping("/{employeeId}/role")
    @PreAuthorize("@rbac.can('EMPLOYEES', 'MANAGE')")
    public EmployeeResponse changeRole(@PathVariable Long employeeId, @Valid @RequestBody ChangeEmployeeRoleRequest request) {
        return employeeService.changeRole(employeeId, request.roleId());
    }
}
