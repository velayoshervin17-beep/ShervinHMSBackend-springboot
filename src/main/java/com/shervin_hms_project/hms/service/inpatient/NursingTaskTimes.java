package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.entity.NursingTask;
import com.shervin_hms_project.hms.entity.NursingTaskOpenTime;
import com.shervin_hms_project.hms.enums.NursingTaskStatus;
import com.shervin_hms_project.hms.repository.NursingTaskOpenTimeRepository;
import com.shervin_hms_project.hms.util.NursingSchedule;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * Keeps every due time of a nursing task open until someone records it, however late. Times that passed are stored the
 * next time the task changes; until then they are worked out from dueAt, so reading a task never writes.
 */
@Component
@RequiredArgsConstructor
class NursingTaskTimes {

    private final NursingTaskOpenTimeRepository openTimeRepository;

    Map<Long, List<LocalDateTime>> stored(Collection<Long> taskIds) {
        return openTimeRepository.findByNursingTaskIdIn(taskIds).stream().collect(Collectors.groupingBy(
                row -> row.getNursingTask().getId(), Collectors.mapping(NursingTaskOpenTime::getDueAt, Collectors.toList())));
    }

    /** Every open time before the given one, oldest first: the stored ones and those the task still has to come to. */
    static TreeSet<LocalDateTime> openBefore(NursingTask task, List<LocalDateTime> stored, LocalDateTime end) {
        TreeSet<LocalDateTime> times = new TreeSet<>(stored);
        if (task.getStatus() == NursingTaskStatus.ACTIVE) {
            LocalDateTime time = task.getDueAt();
            while (time.isBefore(end) && !isAfterLastDay(task, time)) {
                times.add(time);
                if (task.getRepeatHours() == null) {
                    break;
                }
                time = time.plusHours(task.getRepeatHours());
            }
        }
        return times;
    }

    /** What a nurse can record now: every time that passed, and the next one when it is in the shift on now. */
    static List<LocalDateTime> recordable(NursingTask task, List<LocalDateTime> stored, LocalDateTime now) {
        TreeSet<LocalDateTime> times = openBefore(task, stored, NursingSchedule.shiftEnd(now));
        LocalDateTime next = times.higher(now);
        return List.copyOf(next == null ? times : times.headSet(next, true));
    }

    /** Stores the times of a repeating task that passed, so dueAt is again the next one. Call it before any change. */
    void settle(NursingTask task, LocalDateTime now) {
        if (task.getStatus() != NursingTaskStatus.ACTIVE || task.getRepeatHours() == null) {
            return;
        }
        while (!task.getDueAt().isAfter(now) && !isAfterLastDay(task, task.getDueAt())) {
            store(task);
            task.setDueAt(task.getDueAt().plusHours(task.getRepeatHours()));
        }
    }

    /** Settles a task that is about to be closed. A task that is due only once keeps its time too, when that passed. */
    void settleBeforeClosing(NursingTask task, LocalDateTime now) {
        settle(task, now);
        if (task.getStatus() == NursingTaskStatus.ACTIVE && task.getRepeatHours() == null && !task.getDueAt().isAfter(now)) {
            store(task);
        }
    }

    /** True for a time that passed and is still open. */
    boolean isStored(NursingTask task, LocalDateTime time) {
        return openTimeRepository.existsByNursingTaskIdAndDueAt(task.getId(), time);
    }

    /** Removes a stored time because it is recorded now, or because it is dueAt again. */
    void remove(NursingTask task, LocalDateTime time) {
        openTimeRepository.deleteByNursingTaskIdAndDueAt(task.getId(), time);
    }

    /** Completes a repeating task once its last day is over and every time is recorded. */
    void completeWhenFinished(NursingTask task) {
        if (task.getStatus() == NursingTaskStatus.ACTIVE && task.getRepeatHours() != null
                && isAfterLastDay(task, task.getDueAt()) && !openTimeRepository.existsByNursingTaskId(task.getId())) {
            task.setStatus(NursingTaskStatus.COMPLETED);
        }
    }

    private void store(NursingTask task) {
        if (!isStored(task, task.getDueAt())) {
            openTimeRepository.save(NursingTaskOpenTime.builder().nursingTask(task).dueAt(task.getDueAt()).build());
        }
    }

    private static boolean isAfterLastDay(NursingTask task, LocalDateTime time) {
        return task.getRepeatHours() != null && task.getEndsOn() != null && time.toLocalDate().isAfter(task.getEndsOn());
    }
}
