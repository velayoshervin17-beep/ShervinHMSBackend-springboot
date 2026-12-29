package com.shervin_hms_project.hms.service.scheduling;

import com.shervin_hms_project.hms.dto.scheduling.CreatePhysicianScheduleRequest;
import com.shervin_hms_project.hms.dto.scheduling.PhysicianScheduleResponse;

import java.util.List;

public interface PhysicianScheduleService {

    PhysicianScheduleResponse createSchedule(Long doctorProfileId, CreatePhysicianScheduleRequest request);

    PhysicianScheduleResponse updateSchedule(Long doctorProfileId, Long scheduleId, CreatePhysicianScheduleRequest request);

    List<PhysicianScheduleResponse> getSchedules(Long doctorProfileId);
}
