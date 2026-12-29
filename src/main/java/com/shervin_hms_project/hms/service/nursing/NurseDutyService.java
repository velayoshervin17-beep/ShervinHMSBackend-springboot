package com.shervin_hms_project.hms.service.nursing;

import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseCoverRepository;
import com.shervin_hms_project.hms.repository.NurseScheduleChangeRepository;
import com.shervin_hms_project.hms.repository.NurseScheduleRepository;
import com.shervin_hms_project.hms.repository.StaffAbsenceRepository;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.stream.Collectors;

/** The one place that decides which nurse has a patient. */
@Service
@RequiredArgsConstructor
public class NurseDutyService {

    private final NurseScheduleRepository scheduleRepository;
    private final NurseScheduleChangeRepository changeRepository;
    private final StaffAbsenceRepository absenceRepository;
    private final NurseAssignmentRepository assignmentRepository;
    private final NurseCoverRepository coverRepository;

    @Transactional(readOnly = true)
    public NurseCalendar calendar(LocalDate from, LocalDate to) {
        return new NurseCalendar(scheduleRepository.findInUse(from, to), changeRepository.findByDateBetween(from, to),
                absenceRepository.findActiveBetween(from, to));
    }

    @Transactional(readOnly = true)
    public NurseDuty load(Collection<Long> admissionIds, LocalDate from, LocalDate to) {
        return new NurseDuty(calendar(from, to), assignmentRepository.findByAdmissionIdInAndActiveTrue(admissionIds),
                coverRepository.findByActiveTrueAndAdmissionIdInAndDateBetween(admissionIds, from, to));
    }

    /** The names of the nurses who have each patient in the shift that is on now. */
    @Transactional(readOnly = true)
    public Map<Long, List<String>> namesNow(Collection<Long> admissionIds) {
        LocalDateTime now = LocalDateTime.now();
        LocalDate day = NursingSchedule.shiftDay(now);
        NurseDuty duty = load(admissionIds, day, day);
        return admissionIds.stream().collect(Collectors.toMap(id -> id, id -> duty.on(id, day, NursingSchedule.shiftAt(now)).stream()
                .map(nurse -> PersonNames.of(nurse.nurse().getEmployee())).distinct().toList()));
    }
}
