package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.nursing.NurseWorkload.WorkloadTask;
import com.shervin_hms_project.hms.entity.NursingTask;
import com.shervin_hms_project.hms.repository.NursingTaskRepository;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.Comparator;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The nursing tasks that fall in a shift, for showing how much work it is. */
@Component
@RequiredArgsConstructor
public class NursingTaskLoad {

    private final NursingTaskRepository taskRepository;
    private final NursingTaskTimes taskTimes;

    /** By admission, oldest first. The shift that is on now also has what is overdue from before it. */
    public Map<Long, List<WorkloadTask>> inShift(Collection<Long> admissionIds, LocalDate date, String shift) {
        LocalDateTime now = LocalDateTime.now();
        LocalDateTime from = NursingSchedule.shiftStart(date, shift);
        LocalDateTime to = NursingSchedule.shiftEnd(date, shift);
        boolean onNow = !now.isBefore(from) && now.isBefore(to);
        List<NursingTask> tasks = taskRepository.findByAdmissionIdIn(admissionIds);
        Map<Long, List<LocalDateTime>> stored = taskTimes.stored(tasks.stream().map(NursingTask::getId).toList());
        return tasks.stream()
                .flatMap(task -> NursingTaskTimes.openBefore(task, stored.getOrDefault(task.getId(), List.of()), to).stream()
                        .filter(time -> onNow || !time.isBefore(from))
                        .map(time -> new WorkloadTask(task.getAdmission().getId(), PersonNames.of(task.getAdmission().getPatient()),
                                task.getTask(), time, time.isBefore(now))))
                .sorted(Comparator.comparing(WorkloadTask::dueAt))
                .collect(Collectors.groupingBy(WorkloadTask::admissionId));
    }
}
