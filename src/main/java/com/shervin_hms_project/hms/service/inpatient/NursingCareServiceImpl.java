package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.admission.BedLocation;
import com.shervin_hms_project.hms.dto.inpatient.CareActivityResponse;
import com.shervin_hms_project.hms.dto.inpatient.CreateCareActivityRequest;
import com.shervin_hms_project.hms.dto.inpatient.CreateNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.NursingCarePlanResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingShiftListResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskRecordResponse;
import com.shervin_hms_project.hms.dto.inpatient.NursingTaskResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTaskRequest;
import com.shervin_hms_project.hms.dto.inpatient.RecordNursingTasksRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveNursingCarePlanRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateNursingTaskStatusRequest;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.CareActivity;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseCover;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.NursingCarePlan;
import com.shervin_hms_project.hms.entity.NursingTask;
import com.shervin_hms_project.hms.entity.NursingTaskRecord;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.PatientAllergy;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AdmissionStatus;
import com.shervin_hms_project.hms.enums.CareActivityStatus;
import com.shervin_hms_project.hms.enums.NursingTaskPriority;
import com.shervin_hms_project.hms.enums.NursingTaskStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.CareActivityRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseCoverRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.NursingCarePlanRepository;
import com.shervin_hms_project.hms.repository.NursingTaskRecordRepository;
import com.shervin_hms_project.hms.repository.NursingTaskRepository;
import com.shervin_hms_project.hms.repository.PatientAllergyRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.nursing.NurseDuty;
import com.shervin_hms_project.hms.service.nursing.NurseDutyService;
import com.shervin_hms_project.hms.util.NursingSchedule;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.stream.Collectors;
import lombok.RequiredArgsConstructor;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.format.DateTimeFormatter;
import java.util.Collection;
import java.util.Comparator;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Set;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class NursingCareServiceImpl implements NursingCareService {

    private static final String MODULE = "NURSING_TASKS";
    /** The longest activity the care timeline holds. */
    private static final int MAX_ACTIVITY = 400;
    private static final Set<String> SHIFTS = Set.of("AM", "PM", "NT");
    /** Orders and assignments change, so a list for a later day would be out of date. */
    private static final int MAX_DAYS_AHEAD = 7;
    /** A nurse whose assignment ended can be named for this long, for what they wrote down before they left. */
    private static final int HOURS_AFTER_ASSIGNMENT = 24;
    private static final DateTimeFormatter DUE_TIME = DateTimeFormatter.ofPattern("MMM d, h:mm a", Locale.ENGLISH);

    private final NursingCarePlanRepository carePlanRepository;
    private final NursingTaskRepository taskRepository;
    private final CareActivityRepository careActivityRepository;
    private final NursingTaskRecordRepository taskRecordRepository;
    private final NurseAssignmentRepository nurseAssignmentRepository;
    private final NurseCoverRepository nurseCoverRepository;
    private final NurseDutyService dutyService;
    private final NurseProfileRepository nurseProfileRepository;
    private final UserRepository userRepository;
    private final PatientAllergyRepository patientAllergyRepository;
    private final NursingTaskTimes taskTimes;
    private final RbacPermissionEvaluator rbac;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public NursingCarePlanResponse createCarePlan(Long admissionId, SaveNursingCarePlanRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        NursingCarePlan plan = NursingCarePlan.builder().admission(admission).build();
        apply(plan, request);
        NursingCarePlan saved = carePlanRepository.save(plan);
        support.audit(MODULE, "CREATE_NURSING_CARE_PLAN", "NURSING_CARE_PLAN", saved.getId(), admission,
                Map.of(), Map.of("status", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public NursingCarePlanResponse updateCarePlan(Long carePlanId, SaveNursingCarePlanRequest request) {
        NursingCarePlan plan = carePlanRepository.findById(carePlanId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Nursing care plan not found"));
        Admission admission = support.lockActiveAdmission(plan.getAdmission().getId());
        String oldStatus = plan.getStatus().name();
        apply(plan, request);
        NursingCarePlan saved = carePlanRepository.save(plan);
        support.audit(MODULE, "UPDATE_NURSING_CARE_PLAN", "NURSING_CARE_PLAN", saved.getId(), admission,
                Map.of("status", oldStatus), Map.of("status", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NursingCarePlanResponse> getCarePlans(Long admissionId) {
        support.findAdmission(admissionId);
        return carePlanRepository.findByAdmissionIdOrderByIdAsc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public NursingTaskResponse createTask(Long admissionId, CreateNursingTaskRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        String frequency = request.frequency().trim();
        if (!NursingSchedule.isKnown(frequency)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose how often from the list");
        }
        if (request.endsOn() != null && request.endsOn().isBefore(request.dueAt().toLocalDate())) {
            throw new HmsDomainException(BAD_REQUEST, "The last day cannot be before the task is first due");
        }

        NursingTask saved = taskRepository.save(NursingTask.builder()
                .admission(admission)
                .task(request.task().trim())
                .dueAt(request.dueAt().truncatedTo(ChronoUnit.MINUTES))
                .frequency(frequency)
                .repeatHours(NursingSchedule.repeatHours(frequency))
                .endsOn(request.endsOn())
                .priority(request.priority() == null ? NursingTaskPriority.ROUTINE : request.priority())
                .notes(TextValues.trimToNull(request.notes()))
                .build());
        support.audit(MODULE, "CREATE_NURSING_TASK", "NURSING_TASK", saved.getId(), admission,
                Map.of(), Map.of("frequency", frequency, "priority", saved.getPriority().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public NursingTaskResponse updateTaskStatus(Long taskId, UpdateNursingTaskStatusRequest request) {
        NursingTask task = lockTask(taskId);
        NursingTaskStatus oldStatus = task.getStatus();
        if (task.getTreatmentPlanItem() != null) {
            throw new HmsDomainException(CONFLICT, "This task comes from the treatment plan. Change the order there");
        }
        if (isClosed(task)) {
            throw new HmsDomainException(CONFLICT, "This task is already closed");
        }
        if (request.status() == NursingTaskStatus.COMPLETED || request.status() == oldStatus) {
            throw new HmsDomainException(BAD_REQUEST, "A task can be put on hold, resumed or discontinued");
        }
        String reason = TextValues.trimToNull(request.reason());
        if (request.status() != NursingTaskStatus.ACTIVE && reason == null) {
            throw new HmsDomainException(BAD_REQUEST, "Give a reason");
        }

        LocalDateTime now = LocalDateTime.now();
        if (request.status() == NursingTaskStatus.DISCONTINUED) {
            taskTimes.settleBeforeClosing(task, now);
        } else {
            taskTimes.settle(task, now);
        }
        task.setStatus(request.status());
        task.setStatusReason(request.status() == NursingTaskStatus.ACTIVE ? null : reason);
        if (request.status() == NursingTaskStatus.ACTIVE && task.getRepeatHours() != null) {
            // Times that passed while it was on hold were not missed.
            task.setDueAt(NursingSchedule.nextAfter(task.getDueAt(), task.getRepeatHours(), now));
            taskTimes.completeWhenFinished(task);
        }
        NursingTask saved = taskRepository.save(task);
        support.audit(MODULE, "UPDATE_NURSING_TASK_STATUS", "NURSING_TASK", saved.getId(), task.getAdmission(),
                Map.of("status", oldStatus.name()),
                reason == null ? Map.of("status", saved.getStatus().name()) : Map.of("status", saved.getStatus().name(), "reason", reason));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public NursingTaskResponse recordTask(Long taskId, RecordNursingTaskRequest request) {
        NursingTask task = lockTask(taskId);
        LocalDateTime now = LocalDateTime.now();
        return toResponse(record(task, request, now, currentUserService.requireUser(),
                nursesOf(List.of(task), now).getOrDefault(task.getAdmission().getId(), List.of())));
    }

    @Override
    @Transactional
    public List<NursingTaskResponse> recordTasks(RecordNursingTasksRequest request) {
        Set<Long> taskIds = request.entries().stream().map(RecordNursingTasksRequest.Entry::taskId).collect(Collectors.toSet());
        taskRepository.findAdmissionIds(taskIds).forEach(support::lockActiveAdmission);
        Map<Long, NursingTask> tasks = taskRepository.findAllById(taskIds).stream()
                .collect(Collectors.toMap(NursingTask::getId, task -> task));
        if (tasks.size() < taskIds.size()) {
            throw new HmsDomainException(NOT_FOUND, "Nursing task not found");
        }

        LocalDateTime now = LocalDateTime.now();
        User user = currentUserService.requireUser();
        Map<Long, List<NurseProfile>> nurses = nursesOf(tasks.values(), now);
        request.entries().stream().sorted(Comparator.comparing(RecordNursingTasksRequest.Entry::dueAt)).forEach(entry -> {
            NursingTask task = tasks.get(entry.taskId());
            try {
                record(task, entry.toRecord(), now, user, nurses.getOrDefault(task.getAdmission().getId(), List.of()));
            } catch (HmsDomainException refused) {
                throw new HmsDomainException(HttpStatus.valueOf(refused.getStatusCode().value()),
                        "Nothing was saved. %s, %s, %s: %s".formatted(PersonNames.of(task.getAdmission().getPatient()),
                                task.getTask(), entry.dueAt().format(DUE_TIME), refused.getReason()));
            }
        });
        return toResponses(List.copyOf(tasks.values()), null);
    }

    private NursingTask record(NursingTask task, RecordNursingTaskRequest request, LocalDateTime now, User user,
                               List<NurseProfile> assigned) {
        taskTimes.settle(task, now);
        boolean passed = taskTimes.isStored(task, request.dueAt());
        if (!passed && task.getStatus() != NursingTaskStatus.ACTIVE) {
            throw new HmsDomainException(CONFLICT, isClosed(task) ? "This task is already closed" : "This task is on hold");
        }
        if (!passed && !task.getDueAt().equals(request.dueAt())) {
            throw new HmsDomainException(CONFLICT, "Someone already recorded this. Check the task again");
        }
        String notes = TextValues.trimToNull(request.notes());
        if (!request.done() && notes == null) {
            throw new HmsDomainException(BAD_REQUEST, "Write why it was not done");
        }
        NurseProfile other = otherNurse(request, user, assigned);
        LocalDateTime performedAt = request.done() ? performedAt(task, request.performedAt(), now) : null;

        taskRecordRepository.save(NursingTaskRecord.builder()
                .nursingTask(task).dueAt(request.dueAt()).done(request.done()).notes(notes)
                .performedAt(performedAt).recordedAt(now).recordedBy(user).nurseProfile(other)
                .build());
        User nurse = other == null ? user : userRepository.findByEmployeeId(other.getEmployee().getId()).orElse(null);
        support.addActivity(task.getAdmission(), nurse == null ? user : nurse, performedAt == null ? now : performedAt, shorten(task.getTask()),
                nurse == null ? "Nurse: " + PersonNames.of(other.getEmployee()) + (notes == null ? "" : ". " + notes) : notes,
                request.done() ? CareActivityStatus.COMPLETED : CareActivityStatus.NOT_DONE);
        if (passed) {
            taskTimes.remove(task, request.dueAt());
        } else if (task.getRepeatHours() == null) {
            task.setStatus(NursingTaskStatus.COMPLETED);
        } else {
            task.setDueAt(task.getDueAt().plusHours(task.getRepeatHours()));
        }
        taskTimes.completeWhenFinished(task);
        NursingTask saved = taskRepository.save(task);
        Map<String, Object> recorded = new LinkedHashMap<>();
        recorded.put("dueAt", request.dueAt().toString());
        recorded.put("done", request.done());
        if (performedAt != null) {
            recorded.put("performedAt", performedAt.toString());
        }
        if (other != null) {
            recorded.put("nurse", PersonNames.of(other.getEmployee()));
        }
        support.audit(MODULE, "RECORD_NURSING_TASK", "NURSING_TASK", saved.getId(), task.getAdmission(), Map.of(), recorded);
        return saved;
    }

    /** The nurse who did it when that is not the user, or null. A user who is not the patient's nurse has to say who did it. */
    private NurseProfile otherNurse(RecordNursingTaskRequest request, User user, List<NurseProfile> assigned) {
        if (request.nurseProfileId() == null) {
            if (!Boolean.TRUE.equals(request.byMe()) && assigned.stream().noneMatch(nurse -> isNurse(nurse, user))) {
                throw new HmsDomainException(BAD_REQUEST, "Choose who did this task");
            }
            return null;
        }
        NurseProfile nurse = assigned.stream()
                .filter(profile -> profile.getId().equals(request.nurseProfileId())).findFirst()
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Choose a nurse who is assigned to this patient"));
        return isNurse(nurse, user) ? null : nurse;
    }

    private boolean isNurse(NurseProfile profile, User user) {
        return user.getEmployee() != null && profile.getEmployee().getId().equals(user.getEmployee().getId());
    }

    /**
     * The nurses of each admission on every shift: assigned, or covering today or yesterday. A nurse whose assignment
     * ended can still be named for a while.
     */
    private Map<Long, List<NurseProfile>> nursesOf(Collection<NursingTask> tasks, LocalDateTime now) {
        Set<Long> admissionIds = tasks.stream().map(task -> task.getAdmission().getId()).collect(Collectors.toSet());
        LocalDate today = NursingSchedule.shiftDay(now);
        Map<Long, List<NurseProfile>> nurses = new HashMap<>();
        nurseAssignmentRepository.findActiveOrEndedSince(admissionIds, now.minusHours(HOURS_AFTER_ASSIGNMENT)).forEach(assignment ->
                nurses.computeIfAbsent(assignment.getAdmission().getId(), id -> new ArrayList<>()).add(assignment.getNurseProfile()));
        nurseCoverRepository.findByActiveTrueAndAdmissionIdInAndDateBetween(admissionIds, today.minusDays(1), today).forEach(cover ->
                nurses.computeIfAbsent(cover.getAdmission().getId(), id -> new ArrayList<>()).add(cover.getNurseProfile()));
        return nurses;
    }

    /** The computer of the nurse can be a few minutes ahead of the server. */
    private LocalDateTime performedAt(NursingTask task, LocalDateTime performedAt, LocalDateTime now) {
        if (performedAt == null) {
            throw new HmsDomainException(BAD_REQUEST, "Enter the time it was done");
        }
        if (performedAt.isAfter(now.plusMinutes(5))) {
            throw new HmsDomainException(BAD_REQUEST, "The time done cannot be later than now");
        }
        if (performedAt.toLocalDate().isBefore(task.getAdmission().getAdmittedAt().toLocalDate())) {
            throw new HmsDomainException(BAD_REQUEST, "The time done is before the patient was admitted");
        }
        return performedAt.truncatedTo(ChronoUnit.MINUTES);
    }

    @Override
    @Transactional(readOnly = true)
    public NursingShiftListResponse getShiftList(Long nurseProfileId, LocalDate date, String shift) {
        if (!SHIFTS.contains(shift)) {
            throw new HmsDomainException(BAD_REQUEST, "Choose the morning, afternoon or night shift");
        }
        LocalDateTime now = LocalDateTime.now();
        if (date.isAfter(now.toLocalDate().plusDays(MAX_DAYS_AHEAD))) {
            throw new HmsDomainException(BAD_REQUEST, "Choose a date within the next " + MAX_DAYS_AHEAD + " days");
        }
        NurseProfile nurse = nurseProfileRepository.findById(nurseProfileId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Nurse not found"));
        LocalDateTime from = NursingSchedule.shiftStart(date, shift);
        LocalDateTime to = from.plusHours(NursingSchedule.SHIFT_HOURS);

        List<Admission> possible = Stream.concat(
                        nurseAssignmentRepository.findByNurseProfileIdAndActiveTrue(nurseProfileId).stream().map(NurseAssignment::getAdmission),
                        nurseCoverRepository.findByActiveTrueAndNurseProfileIdAndDateBetween(nurseProfileId, date, date).stream()
                                .map(NurseCover::getAdmission))
                .filter(admission -> admission.getStatus() == AdmissionStatus.ADMITTED)
                .distinct()
                .toList();
        NurseDuty duty = dutyService.load(possible.stream().map(Admission::getId).toList(), date, date);
        List<Admission> admissions = possible.stream()
                .filter(admission -> duty.has(nurseProfileId, admission.getId(), date, shift))
                .sorted(Comparator.comparing(NursingCareServiceImpl::bedOrder))
                .toList();
        Map<Long, List<NursingTask>> tasks = taskRepository.findByAdmissionIdIn(admissions.stream().map(Admission::getId).toList())
                .stream().collect(Collectors.groupingBy(task -> task.getAdmission().getId()));
        Map<Long, List<LocalDateTime>> stored = taskTimes.stored(
                tasks.values().stream().flatMap(List::stream).map(NursingTask::getId).toList());
        Map<Long, List<String>> allergies = rbac.can("MEDICAL_RECORDS", "VIEW")
                ? patientAllergyRepository.findByPatientIdInAndActiveTrueOrderByIdAsc(
                        admissions.stream().map(admission -> admission.getPatient().getId()).toList()).stream()
                        .collect(Collectors.groupingBy(allergy -> allergy.getPatient().getId(),
                                Collectors.mapping(PatientAllergy::getAllergen, Collectors.toList())))
                : null;

        List<NursingShiftListResponse.ShiftPatient> patients = new ArrayList<>();
        for (Admission admission : admissions) {
            List<NursingShiftListResponse.DueTask> due = tasks.getOrDefault(admission.getId(), List.of()).stream()
                    .flatMap(task -> NursingTaskTimes.openBefore(task, stored.getOrDefault(task.getId(), List.of()), to).stream()
                            .map(time -> new NursingShiftListResponse.DueTask(
                                    task.getId(), task.getTask(), time, task.getPriority(), task.getNotes())))
                    .sorted(Comparator.comparing(NursingShiftListResponse.DueTask::dueAt))
                    .toList();
            Patient patient = admission.getPatient();
            patients.add(new NursingShiftListResponse.ShiftPatient(admission.getId(), PersonNames.of(patient), patient.getPatientNo(),
                    patient.getDateOfBirth(), patient.getSex(), BedLocation.of(admission.getBed()),
                    allergies == null ? null : allergies.getOrDefault(patient.getId(), List.of()),
                    due.stream().filter(row -> !row.dueAt().isBefore(from)).toList(),
                    due.stream().filter(row -> row.dueAt().isBefore(from) && !row.dueAt().isAfter(now)).toList()));
        }
        return new NursingShiftListResponse(PersonNames.of(nurse.getEmployee()), from, to, patients);
    }

    private static String bedOrder(Admission admission) {
        BedLocation location = BedLocation.of(admission.getBed());
        return location == null ? "" : location.ward() + " " + location.room() + " " + location.bed();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NursingTaskRecordResponse> getTaskRecords(Long taskId) {
        if (!taskRepository.existsById(taskId)) {
            throw new HmsDomainException(NOT_FOUND, "Nursing task not found");
        }
        return taskRecordRepository.findByNursingTaskIdOrderByIdDesc(taskId).stream().map(this::toResponse).toList();
    }

    @Override
    @Transactional(readOnly = true)
    public List<NursingTaskResponse> getTasks(Long admissionId) {
        support.findAdmission(admissionId);
        return toResponses(taskRepository.findByAdmissionIdOrderByDueAtAsc(admissionId), null);
    }

    @Override
    @Transactional(readOnly = true)
    public List<NursingTaskResponse> getTasksForActiveAdmissions(Long nurseProfileId) {
        return toResponses(taskRepository.findByAdmission_StatusOrderByDueAtAsc(AdmissionStatus.ADMITTED), nurseProfileId);
    }

    /** Locks the admission before loading the task, so two people cannot record the same time. */
    private NursingTask lockTask(Long taskId) {
        Long admissionId = taskRepository.findAdmissionId(taskId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Nursing task not found"));
        support.lockActiveAdmission(admissionId);
        return taskRepository.findById(taskId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Nursing task not found"));
    }

    private boolean isClosed(NursingTask task) {
        return task.getStatus() == NursingTaskStatus.COMPLETED || task.getStatus() == NursingTaskStatus.DISCONTINUED;
    }

    private String shorten(String activity) {
        return activity.length() <= MAX_ACTIVITY ? activity : activity.substring(0, MAX_ACTIVITY - 1) + "…";
    }

    @Override
    @Transactional
    public CareActivityResponse addActivity(Long admissionId, CreateCareActivityRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        CareActivity saved = support.addActivity(admission, currentUserService.requireUser(), LocalDateTime.now(),
                request.activity().trim(), request.notes(), CareActivityStatus.COMPLETED);
        support.audit(MODULE, "ADD_CARE_ACTIVITY", "CARE_ACTIVITY", saved.getId(), admission,
                Map.of(), Map.of("admissionId", admissionId));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<CareActivityResponse> getActivities(Long admissionId) {
        support.findAdmission(admissionId);
        return careActivityRepository.findByAdmissionIdOrderByPerformedAtDescIdDesc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    private void apply(NursingCarePlan plan, SaveNursingCarePlanRequest request) {
        if (request.reviewDate() != null && request.reviewDate().isBefore(request.startDate())) {
            throw new HmsDomainException(BAD_REQUEST, "Review date cannot be before the start date");
        }
        plan.setCareNeed(request.careNeed().trim());
        plan.setGoal(TextValues.trimToNull(request.goal()));
        plan.setIntervention(request.intervention().trim());
        plan.setFrequency(TextValues.trimToNull(request.frequency()));
        plan.setAssignedTo(TextValues.trimToNull(request.assignedTo()));
        plan.setStartDate(request.startDate());
        plan.setReviewDate(request.reviewDate());
        if (request.status() != null) {
            plan.setStatus(request.status());
        }
    }

    private NursingTaskResponse toResponse(NursingTask task) {
        return toResponses(List.of(task), null).getFirst();
    }

    /** With a nurse, only the open tasks of that nurse's shift and the closed tasks of their patients. */
    private List<NursingTaskResponse> toResponses(List<NursingTask> tasks, Long nurseProfileId) {
        if (tasks.isEmpty()) {
            return List.of();
        }
        LocalDateTime now = LocalDateTime.now();
        Map<Long, List<NurseProfile>> nurses = nursesOf(tasks, now);
        Map<Long, NursingTaskRecord> latest = taskRecordRepository.findLatest(tasks.stream().map(NursingTask::getId).toList()).stream()
                .collect(Collectors.toMap(row -> row.getNursingTask().getId(), row -> row));
        Map<Long, List<LocalDateTime>> stored = taskTimes.stored(tasks.stream().map(NursingTask::getId).toList());
        LocalDate today = NursingSchedule.shiftDay(now);
        Map<Long, List<LocalDateTime>> open = tasks.stream().collect(Collectors.toMap(NursingTask::getId,
                task -> NursingTaskTimes.recordable(task, stored.getOrDefault(task.getId(), List.of()), now)));
        NurseDuty duty = dutyService.load(tasks.stream().map(task -> task.getAdmission().getId()).collect(Collectors.toSet()),
                open.values().stream().flatMap(List::stream).map(NursingSchedule::shiftDay).min(Comparator.naturalOrder())
                        .filter(day -> day.isBefore(today)).orElse(today),
                tasks.stream().map(NursingTask::getDueAt).map(NursingSchedule::shiftDay).max(Comparator.naturalOrder())
                        .filter(day -> day.isAfter(today)).orElse(today));
        List<NursingTaskResponse> responses = new ArrayList<>();
        for (NursingTask task : tasks) {
            Long admissionId = task.getAdmission().getId();
            List<LocalDateTime> times = open.get(task.getId());
            boolean late = !times.isEmpty() && times.getFirst().isBefore(now);
            // What is overdue falls to whoever is on shift now.
            LocalDateTime doneFrom = late ? now
                    : isClosed(task) ? null
                    : task.getDueAt().isBefore(now) ? now : task.getDueAt();
            String shift = doneFrom == null ? null : NursingSchedule.shiftAt(doneFrom);
            List<NurseProfile> responsible = shift == null ? List.of()
                    : duty.on(admissionId, NursingSchedule.shiftDay(doneFrom), shift).stream().map(NurseDuty.OnDuty::nurse).distinct().toList();
            // The nurse of an earlier shift may still have to enter what they did.
            if (nurseProfileId == null || isOneOf(responsible, nurseProfileId)
                    || shift == null && isPatientOf(nurseProfileId, admissionId, duty, today)
                    || times.stream().anyMatch(time -> duty.has(nurseProfileId, admissionId, NursingSchedule.shiftDay(time), NursingSchedule.shiftAt(time)))) {
                responses.add(toResponse(task, times, late, shift, responsible, nurses.getOrDefault(admissionId, List.of()), latest.get(task.getId())));
            }
        }
        return responses;
    }

    private static boolean isOneOf(List<NurseProfile> nurses, Long nurseProfileId) {
        return nurses.stream().anyMatch(nurse -> nurse.getId().equals(nurseProfileId));
    }

    private static boolean isPatientOf(Long nurseProfileId, Long admissionId, NurseDuty duty, LocalDate today) {
        return isOneOf(duty.assignments(admissionId).stream().map(NurseAssignment::getNurseProfile).toList(), nurseProfileId)
                || isOneOf(duty.covers(admissionId).stream().filter(cover -> cover.getDate().equals(today))
                        .map(NurseCover::getNurseProfile).toList(), nurseProfileId);
    }

    private NursingCarePlanResponse toResponse(NursingCarePlan plan) {
        return new NursingCarePlanResponse(
                plan.getId(),
                plan.getAdmission().getId(),
                plan.getCareNeed(),
                plan.getGoal(),
                plan.getIntervention(),
                plan.getFrequency(),
                plan.getAssignedTo(),
                plan.getStartDate(),
                plan.getReviewDate(),
                plan.getStatus()
        );
    }

    private NursingTaskResponse toResponse(NursingTask task, List<LocalDateTime> times, boolean late, String shift,
                                           List<NurseProfile> nurses, List<NurseProfile> recent, NursingTaskRecord latest) {
        Patient patient = task.getAdmission().getPatient();
        return new NursingTaskResponse(
                task.getId(),
                task.getAdmission().getId(),
                patient.getId(),
                PersonNames.of(patient),
                BedLocation.of(task.getAdmission().getBed()),
                task.getTreatmentPlanItem() == null ? null : task.getTreatmentPlanItem().getId(),
                task.getTask(),
                !times.isEmpty() ? times.getFirst() : isClosed(task) && latest != null ? latest.getDueAt() : task.getDueAt(),
                times,
                task.getFrequency(),
                task.getRepeatHours() != null,
                task.getEndsOn(),
                task.getPriority(),
                task.getStatus(),
                task.getStatusReason(),
                late,
                shift,
                nurses.stream().map(nurse -> PersonNames.of(nurse.getEmployee())).toList(),
                recent.stream()
                        .map(nurse -> new NursingTaskResponse.AssignedNurse(nurse.getId(), PersonNames.of(nurse.getEmployee())))
                        .distinct().toList(),
                task.getNotes(),
                latest == null ? null : toResponse(latest)
        );
    }

    private NursingTaskRecordResponse toResponse(NursingTaskRecord row) {
        String recordedBy = row.getRecordedBy() == null ? null : PersonNames.of(row.getRecordedBy());
        return new NursingTaskRecordResponse(row.getId(), row.getDueAt(), Boolean.TRUE.equals(row.getDone()), row.getNotes(),
                row.getPerformedAt(), row.getRecordedAt(),
                row.getNurseProfile() == null ? recordedBy : PersonNames.of(row.getNurseProfile().getEmployee()), recordedBy);
    }

    private CareActivityResponse toResponse(CareActivity activity) {
        return new CareActivityResponse(
                activity.getId(),
                activity.getAdmission().getId(),
                activity.getPerformedAt(),
                activity.getActivity(),
                activity.getNotes(),
                activity.getStatus(),
                activity.getPerformedBy().getId(),
                PersonNames.of(activity.getPerformedBy())
        );
    }
}
