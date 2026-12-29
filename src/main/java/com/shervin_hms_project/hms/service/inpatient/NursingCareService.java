package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.CareActivityResponse;
import com.shervin_hms_project.hms.dto.inpatient.CreateCareActivityRequest;
import com.shervin_hms_project.hms.dto.inpatient.CreateNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.NursingCarePlanResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskRecordResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingShiftListResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTasksRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveNursingCarePlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateNursingTaskStatusRequest;

import java.time.LocalDate;
import java.util.List;

public interface NursingCareService {

    NursingCarePlanResponse createCarePlan(Long admissionId, SaveNursingCarePlanRequest request);

    NursingCarePlanResponse updateCarePlan(Long carePlanId, SaveNursingCarePlanRequest request);

    List<NursingCarePlanResponse> getCarePlans(Long admissionId);

    NursingTaskResponse createTask(Long admissionId, CreateNursingTaskRequest request);

    NursingTaskResponse updateTaskStatus(Long taskId, UpdateNursingTaskStatusRequest request);

    NursingTaskResponse recordTask(Long taskId, RecordNursingTaskRequest request);

    /** Saves all entries or none. Returns the tasks they belong to. */
    List<NursingTaskResponse> recordTasks(RecordNursingTasksRequest request);

    NursingShiftListResponse getShiftList(Long nurseProfileId, LocalDate date, String shift);

    List<NursingTaskRecordResponse> getTaskRecords(Long taskId);

    List<NursingTaskResponse> getTasks(Long admissionId);

    List<NursingTaskResponse> getTasksForActiveAdmissions(Long nurseProfileId);

    CareActivityResponse addActivity(Long admissionId, CreateCareActivityRequest request);

    List<CareActivityResponse> getActivities(Long admissionId);
}
