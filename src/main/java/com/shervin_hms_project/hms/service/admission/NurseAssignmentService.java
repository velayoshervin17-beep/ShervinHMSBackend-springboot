package com.shervin_hms_project.hms.service.admission;

import com.shervin_hms_project.hms.dto.admission.AssignNurseRequest;
import com.shervin_hms_project.hms.dto.admission.NurseAssignmentResponse;

import java.util.List;

public interface NurseAssignmentService {

    NurseAssignmentResponse assign(Long admissionId, AssignNurseRequest request);

    NurseAssignmentResponse endAssignment(Long assignmentId);

    List<NurseAssignmentResponse> getByAdmission(Long admissionId, boolean includeEnded);
}
