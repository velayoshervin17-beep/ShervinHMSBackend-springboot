package com.shervin_hms_project.hms.service.document;

import com.shervin_hms_project.hms.enums.DocumentGroup;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.staff.EmployeeService;
import lombok.RequiredArgsConstructor;
import org.springframework.security.access.AccessDeniedException;
import org.springframework.stereotype.Component;

/** Who may see and who may change each kind of file. Every document endpoint asks here. */
@Component
@RequiredArgsConstructor
public class DocumentAccess {

    private final RbacPermissionEvaluator rbac;
    private final EmployeeService employeeService;

    public void requireRead(DocumentGroup group) {
        // Photos of employees are shown next to their name all over the app.
        if (group != DocumentGroup.EMPLOYEE_PHOTO) {
            require(group, "VIEW");
        }
    }

    public void requireWrite(DocumentGroup group, DocumentOwner owner) {
        require(group, "WRITE");
        if (!owner.isPatient()) {
            employeeService.requireChangeable(owner.employeeId());
        }
    }

    private void require(DocumentGroup group, String action) {
        if (!rbac.can(module(group), action)) {
            throw new AccessDeniedException("No " + action + " permission for " + group);
        }
    }

    private static String module(DocumentGroup group) {
        return switch (group) {
            case PATIENT_PHOTO -> "PATIENTS";
            case PATIENT_ID -> "PATIENT_IDS";
            case MEDICAL_FILE -> "MEDICAL_RECORDS";
            case EMPLOYEE_PHOTO, EMPLOYEE_FILE -> "EMPLOYEES";
        };
    }
}
