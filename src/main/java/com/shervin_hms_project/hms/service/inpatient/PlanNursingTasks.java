package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.entity.NursingTask;
import com.shervin_hms_project.hms.entity.TreatmentPlanItem;
import com.shervin_hms_project.hms.enums.NursingTaskStatus;
import com.shervin_hms_project.hms.enums.TreatmentPlanItemCategory;
import com.shervin_hms_project.hms.enums.TreatmentPlanItemStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.NursingTaskRepository;
import com.shervin_hms_project.hms.util.NursingSchedule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.EnumSet;
import java.util.Map;
import java.util.Objects;
import java.util.Set;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;

/** Keeps the nursing task of a treatment plan item the same as the item. The plan is changed, never the task. */
@Component
@RequiredArgsConstructor
class PlanNursingTasks {

    /** Orders that nurses carry out. Others are added to the nursing tasks by hand. */
    private static final Set<TreatmentPlanItemCategory> AUTOMATIC = EnumSet.of(
            TreatmentPlanItemCategory.MONITORING, TreatmentPlanItemCategory.NURSING_CARE, TreatmentPlanItemCategory.ACTIVITY);

    private final NursingTaskRepository taskRepository;
    private final NursingTaskTimes taskTimes;
    private final InpatientRecordSupport support;

    void onCreated(TreatmentPlanItem item) {
        if (AUTOMATIC.contains(item.getCategory()) && isOpen(item)) {
            add(item);
        }
    }

    void add(TreatmentPlanItem item) {
        if (item.getCategory() == TreatmentPlanItemCategory.MEDICATION) {
            throw new HmsDomainException(BAD_REQUEST, "Doses are recorded under Medication, not as nursing tasks");
        }
        if (!isOpen(item)) {
            throw new HmsDomainException(CONFLICT, "Only an active order can become a nursing task");
        }
        if (taskRepository.findByTreatmentPlanItemId(item.getId()).isPresent()) {
            throw new HmsDomainException(CONFLICT, "This order is already a nursing task");
        }
        NursingTask task = NursingTask.builder().admission(item.getAdmission()).treatmentPlanItem(item).build();
        copy(item, task);
        task.setStatus(statusOf(item));
        task.setDueAt(firstDue(item, task.getRepeatHours()));
        NursingTask saved = taskRepository.save(task);
        support.audit("NURSING_TASKS", "CREATE_NURSING_TASK", "NURSING_TASK", saved.getId(), item.getAdmission(),
                Map.of(), Map.of("treatmentPlanItemId", item.getId()));
    }

    /** before: the item's start, frequency and status until now. */
    void onUpdated(TreatmentPlanItem item, Schedule before) {
        NursingTask task = taskRepository.findByTreatmentPlanItemId(item.getId()).orElse(null);
        if (task == null) {
            return;
        }
        LocalDateTime now = LocalDateTime.now();
        boolean closing = !isOpen(item);
        if (closing) {
            taskTimes.settleBeforeClosing(task, now);
        } else {
            taskTimes.settle(task, now);
        }
        LocalDate lastDay = task.getEndsOn();
        copy(item, task);
        boolean statusChanged = before.status() != item.getStatus();
        // A task that was done to the end stays closed until the doctor changes the order's status or gives it more days.
        boolean extended = task.getStatus() == NursingTaskStatus.COMPLETED && task.getRepeatHours() != null && lastDay != null
                && (item.getEndDate() == null || item.getEndDate().isAfter(lastDay));
        if (statusChanged || extended) {
            task.setStatus(statusOf(item));
            task.setStatusReason(null);
        }
        if (task.getStatus() == NursingTaskStatus.ACTIVE) {
            if (!before.sameTimes(item)) {
                task.setDueAt(firstDue(item, task.getRepeatHours()));
            } else if ((statusChanged || extended) && task.getRepeatHours() != null) {
                task.setDueAt(NursingSchedule.nextAfter(task.getDueAt(), task.getRepeatHours(), now));
            }
            taskTimes.remove(task, task.getDueAt());
            taskTimes.completeWhenFinished(task);
        }
        taskRepository.save(task);
    }

    private void copy(TreatmentPlanItem item, NursingTask task) {
        String frequency = item.getFrequency() == null ? NursingSchedule.ONCE : item.getFrequency();
        if (!NursingSchedule.isKnown(frequency)) {
            throw new HmsDomainException(BAD_REQUEST,
                    "Nurses need to know when this is due. Edit the order and choose how often from the list");
        }
        task.setTask(item.getDescription());
        task.setNotes(item.getInstructions());
        task.setFrequency(frequency);
        task.setRepeatHours(NursingSchedule.repeatHours(frequency));
        task.setEndsOn(item.getEndDate());
    }

    /** Without a start time, an order that already started is due at the next full hour, and a later one at 8 AM. */
    private LocalDateTime firstDue(TreatmentPlanItem item, Integer repeatHours) {
        LocalDateTime now = LocalDateTime.now();
        if (item.getStartTime() == null) {
            return item.getStartDate().isAfter(now.toLocalDate())
                    ? item.getStartDate().atTime(8, 0)
                    : now.truncatedTo(ChronoUnit.HOURS).plusHours(1);
        }
        LocalDateTime start = item.getStartDate().atTime(item.getStartTime());
        return repeatHours == null ? start : NursingSchedule.nextAfter(start, repeatHours, now);
    }

    private boolean isOpen(TreatmentPlanItem item) {
        return item.getStatus() == TreatmentPlanItemStatus.ACTIVE || item.getStatus() == TreatmentPlanItemStatus.ON_HOLD;
    }

    private NursingTaskStatus statusOf(TreatmentPlanItem item) {
        return NursingTaskStatus.valueOf(item.getStatus().name());
    }

    record Schedule(LocalDate startDate, LocalTime startTime, String frequency, TreatmentPlanItemStatus status) {

        static Schedule of(TreatmentPlanItem item) {
            return new Schedule(item.getStartDate(), item.getStartTime(), item.getFrequency(), item.getStatus());
        }

        boolean sameTimes(TreatmentPlanItem item) {
            return Objects.equals(startDate, item.getStartDate()) && Objects.equals(startTime, item.getStartTime())
                    && Objects.equals(frequency, item.getFrequency());
        }
    }
}
