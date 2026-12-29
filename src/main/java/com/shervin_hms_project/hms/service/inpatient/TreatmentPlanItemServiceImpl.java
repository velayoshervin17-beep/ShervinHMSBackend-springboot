package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.SaveTreatmentPlanItemRequest;
import com.shervin_hms_project.hms.dto.inpatient.TreatmentPlanItemResponse;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.TreatmentPlanItem;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.NursingTaskRepository;
import com.shervin_hms_project.hms.repository.TreatmentPlanItemRepository;
import com.shervin_hms_project.hms.repository.TreatmentPlanRepository;
import com.shervin_hms_project.hms.util.TextValues;
import java.util.Set;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class TreatmentPlanItemServiceImpl implements TreatmentPlanItemService {

    private final TreatmentPlanItemRepository itemRepository;
    private final TreatmentPlanRepository treatmentPlanRepository;
    private final NursingTaskRepository nursingTaskRepository;
    private final PlanNursingTasks planNursingTasks;
    private final InpatientRecordSupport support;

    @Override
    @Transactional
    public TreatmentPlanItemResponse create(Long admissionId, SaveTreatmentPlanItemRequest request) {
        Admission admission = support.lockActiveAdmission(admissionId);
        if (treatmentPlanRepository.findFirstByAdmissionIdOrderByVersionDesc(admissionId).isEmpty()) {
            throw new HmsDomainException(CONFLICT, "Write the treatment plan before adding orders and activities");
        }
        TreatmentPlanItem item = TreatmentPlanItem.builder().admission(admission).build();
        apply(item, request);
        TreatmentPlanItem saved = itemRepository.save(item);
        support.audit("TREATMENT_PLANS", "CREATE_TREATMENT_PLAN_ITEM", "TREATMENT_PLAN_ITEM", saved.getId(), admission,
                Map.of(), snapshot(saved));
        planNursingTasks.onCreated(saved);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public TreatmentPlanItemResponse update(Long itemId, SaveTreatmentPlanItemRequest request) {
        Long admissionId = itemRepository.findAdmissionId(itemId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Treatment plan item not found"));
        // Lock before loading the item, so the audit log records the values that were really replaced.
        Admission admission = support.lockActiveAdmission(admissionId);
        TreatmentPlanItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Treatment plan item not found"));
        Map<String, Object> oldValues = snapshot(item);
        PlanNursingTasks.Schedule before = PlanNursingTasks.Schedule.of(item);
        apply(item, request);
        TreatmentPlanItem saved = itemRepository.save(item);
        support.audit("TREATMENT_PLANS", "UPDATE_TREATMENT_PLAN_ITEM", "TREATMENT_PLAN_ITEM", saved.getId(), admission,
                oldValues, snapshot(saved));
        planNursingTasks.onUpdated(saved, before);
        return toResponse(saved);
    }

    @Override
    @Transactional
    public TreatmentPlanItemResponse addToNursingTasks(Long itemId) {
        Long admissionId = itemRepository.findAdmissionId(itemId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Treatment plan item not found"));
        support.lockActiveAdmission(admissionId);
        TreatmentPlanItem item = itemRepository.findById(itemId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Treatment plan item not found"));
        planNursingTasks.add(item);
        return toResponse(item);
    }

    @Override
    @Transactional(readOnly = true)
    public List<TreatmentPlanItemResponse> getByAdmission(Long admissionId) {
        support.findAdmission(admissionId);
        Set<Long> withTask = nursingTaskRepository.findPlanItemIds(admissionId);
        return itemRepository.findByAdmissionIdOrderByIdAsc(admissionId).stream()
                .map(item -> toResponse(item, withTask.contains(item.getId())))
                .toList();
    }

    private void apply(TreatmentPlanItem item, SaveTreatmentPlanItemRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new HmsDomainException(BAD_REQUEST, "End date cannot be before the start date");
        }
        item.setCategory(request.category());
        item.setDescription(request.description().trim());
        item.setInstructions(TextValues.trimToNull(request.instructions()));
        item.setFrequency(TextValues.trimToNull(request.frequency()));
        item.setStartDate(request.startDate());
        item.setStartTime(request.startTime());
        item.setEndDate(request.endDate());
        item.setResponsible(TextValues.trimToNull(request.responsible()));
        if (request.status() != null) {
            item.setStatus(request.status());
        }
    }

    private Map<String, Object> snapshot(TreatmentPlanItem item) {
        return Map.of(
                "category", item.getCategory().name(),
                "description", item.getDescription(),
                "status", item.getStatus().name());
    }

    private TreatmentPlanItemResponse toResponse(TreatmentPlanItem item) {
        return toResponse(item, nursingTaskRepository.findByTreatmentPlanItemId(item.getId()).isPresent());
    }

    private TreatmentPlanItemResponse toResponse(TreatmentPlanItem item, boolean nursingTask) {
        return new TreatmentPlanItemResponse(
                item.getId(),
                item.getAdmission().getId(),
                item.getCategory(),
                item.getDescription(),
                item.getInstructions(),
                item.getFrequency(),
                item.getStartDate(),
                item.getStartTime(),
                item.getEndDate(),
                item.getResponsible(),
                item.getStatus(),
                nursingTask
        );
    }
}
