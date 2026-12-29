package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.MarResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationAdministrationResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationOrderResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordMedicationAdministrationRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveMedicationOrderRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateMedicationOrderStatusRequest;
import com.shervin_hms_project.hms.entity.Admission;
import com.shervin_hms_project.hms.entity.MedicationAdministration;
import com.shervin_hms_project.hms.entity.MedicationOrder;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.CareActivityStatus;
import com.shervin_hms_project.hms.enums.DoseState;
import com.shervin_hms_project.hms.enums.MedicationAdministrationStatus;
import com.shervin_hms_project.hms.enums.MedicationOrderStatus;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.MedicationAdministrationRepository;
import com.shervin_hms_project.hms.repository.MedicationOrderRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.TextValues;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.TreeSet;
import java.util.function.Function;
import java.util.stream.Collectors;
import java.util.stream.Stream;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class MedicationServiceImpl implements MedicationService {

    private static final int DUE_WINDOW_MINUTES = 60;
    private static final int OVERDUE_GRACE_MINUTES = 30;

    private final MedicationOrderRepository orderRepository;
    private final MedicationAdministrationRepository administrationRepository;
    private final InpatientRecordSupport support;
    private final CurrentUserService currentUserService;

    @Override
    @Transactional
    public MedicationOrderResponse createOrder(Long admissionId, SaveMedicationOrderRequest request) {
        validateDates(request);
        Admission admission = support.lockActiveAdmission(admissionId);
        MedicationOrder order = MedicationOrder.builder()
                .admission(admission)
                .prescribingDoctor(currentUserService.requireResponsibleDoctor(request.doctorProfileId()))
                .build();
        apply(order, request);
        MedicationOrder saved = orderRepository.save(order);

        support.audit("MEDICATION_ORDERS", "CREATE_MEDICATION_ORDER", "MEDICATION_ORDER", saved.getId(), admission,
                Map.of(), snapshot(saved));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public MedicationOrderResponse updateOrder(Long orderId, SaveMedicationOrderRequest request) {
        validateDates(request);
        MedicationOrder order = lockOpenOrder(orderId);
        Map<String, Object> oldValues = snapshot(order);
        order.setPrescribingDoctor(currentUserService.requireResponsibleDoctor(request.doctorProfileId()));
        apply(order, request);
        MedicationOrder saved = orderRepository.save(order);

        support.audit("MEDICATION_ORDERS", "UPDATE_MEDICATION_ORDER", "MEDICATION_ORDER", saved.getId(),
                saved.getAdmission(), oldValues, snapshot(saved));
        return toResponse(saved);
    }

    @Override
    @Transactional
    public MedicationOrderResponse updateOrderStatus(Long orderId, UpdateMedicationOrderStatusRequest request) {
        MedicationOrder order = lockOpenOrder(orderId);
        MedicationOrderStatus oldStatus = order.getStatus();
        order.setStatus(request.status());
        if (request.status() == MedicationOrderStatus.DISCONTINUED) {
            LocalDate today = LocalDate.now();
            order.setEndDate(today.isBefore(order.getStartDate()) ? order.getStartDate() : today);
        }
        MedicationOrder saved = orderRepository.save(order);

        support.audit("MEDICATION_ORDERS", "UPDATE_MEDICATION_ORDER_STATUS", "MEDICATION_ORDER", saved.getId(),
                saved.getAdmission(), Map.of("status", oldStatus.name()), Map.of("status", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicationOrderResponse> getOrders(Long admissionId) {
        support.findAdmission(admissionId);
        return orderRepository.findByAdmissionIdOrderByIdAsc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional
    public MedicationAdministrationResponse recordAdministration(
            Long orderId, RecordMedicationAdministrationRequest request) {
        MedicationOrder order = lockOpenOrder(orderId);
        LocalDateTime now = LocalDateTime.now();
        String notes = TextValues.trimToNull(request.notes());

        if (order.getStatus() != MedicationOrderStatus.ACTIVE) {
            throw new HmsDomainException(CONFLICT, "This medication order is on hold");
        }
        if (!order.getTimes().contains(request.scheduledTime()) || !isScheduledOn(order, request.doseDate())) {
            throw new HmsDomainException(BAD_REQUEST, "This dose is not on the order's schedule");
        }
        if (request.doseDate().isAfter(now.toLocalDate())) {
            throw new HmsDomainException(BAD_REQUEST, "Future doses cannot be recorded");
        }
        if (request.administeredAt().isAfter(now)) {
            throw new HmsDomainException(BAD_REQUEST, "The actual time cannot be in the future");
        }
        if (request.status() != MedicationAdministrationStatus.GIVEN && notes == null) {
            throw new HmsDomainException(BAD_REQUEST, "Give the reason the dose was not given");
        }
        if (administrationRepository.existsByMedicationOrderIdAndDoseDateAndScheduledTime(
                orderId, request.doseDate(), request.scheduledTime())) {
            throw new HmsDomainException(CONFLICT, "This dose has already been recorded");
        }

        User user = currentUserService.requireUser();
        MedicationAdministration saved = administrationRepository.save(MedicationAdministration.builder()
                .medicationOrder(order)
                .doseDate(request.doseDate())
                .scheduledTime(request.scheduledTime())
                .status(request.status())
                .administeredAt(request.administeredAt())
                .notes(notes)
                .administeredBy(user)
                .build());

        boolean given = saved.getStatus() == MedicationAdministrationStatus.GIVEN;
        String outcome = given ? "administered" : saved.getStatus().name().toLowerCase().replace('_', ' ');
        support.addActivity(order.getAdmission(), user, saved.getAdministeredAt(),
                "Medication " + outcome + ": " + describe(order), notes,
                given ? CareActivityStatus.COMPLETED : CareActivityStatus.valueOf(saved.getStatus().name()));
        support.audit("MEDICATION_ADMINISTRATION", "RECORD_MEDICATION_ADMINISTRATION", "MEDICATION_ADMINISTRATION",
                saved.getId(), order.getAdmission(), Map.of(),
                Map.of("medicationOrderId", orderId, "doseDate", saved.getDoseDate(),
                        "scheduledTime", saved.getScheduledTime(), "status", saved.getStatus().name()));
        return toResponse(saved);
    }

    @Override
    @Transactional(readOnly = true)
    public List<MedicationAdministrationResponse> getAdministrationHistory(Long admissionId) {
        support.findAdmission(admissionId);
        return administrationRepository
                .findByMedicationOrder_Admission_IdOrderByAdministeredAtDescIdDesc(admissionId).stream()
                .map(this::toResponse)
                .toList();
    }

    @Override
    @Transactional(readOnly = true)
    public MarResponse getMar(Long admissionId, LocalDate date) {
        support.findAdmission(admissionId);
        LocalDateTime now = LocalDateTime.now();
        LocalDate marDate = date == null ? now.toLocalDate() : date;

        Map<Long, List<MedicationAdministration>> recordedByOrder = administrationRepository
                .findByMedicationOrder_Admission_IdAndDoseDate(admissionId, marDate).stream()
                .collect(Collectors.groupingBy(administration -> administration.getMedicationOrder().getId()));

        List<MarResponse.MarOrder> orders = orderRepository.findByAdmissionIdOrderByIdAsc(admissionId).stream()
                .filter(order -> order.getStatus() != MedicationOrderStatus.DISCONTINUED)
                .filter(order -> !order.getTimes().isEmpty() && isScheduledOn(order, marDate))
                .map(order -> new MarResponse.MarOrder(toResponse(order),
                        doses(order, marDate, now, recordedByOrder.getOrDefault(order.getId(), List.of()))))
                .toList();
        return new MarResponse(admissionId, marDate, orders);
    }

    static DoseState doseState(MedicationOrderStatus orderStatus, LocalDateTime scheduledAt, LocalDateTime now) {
        if (orderStatus == MedicationOrderStatus.ON_HOLD) {
            return DoseState.ON_HOLD;
        }
        if (scheduledAt.isBefore(now.minusMinutes(OVERDUE_GRACE_MINUTES))) {
            return DoseState.OVERDUE;
        }
        return scheduledAt.isAfter(now.plusMinutes(DUE_WINDOW_MINUTES)) ? DoseState.UPCOMING : DoseState.DUE;
    }

    private List<MarResponse.MarDose> doses(MedicationOrder order, LocalDate date, LocalDateTime now,
                                            List<MedicationAdministration> recorded) {
        Map<LocalTime, MedicationAdministration> byTime = recorded.stream()
                .collect(Collectors.toMap(MedicationAdministration::getScheduledTime, Function.identity()));
        // A recorded dose stays visible even if its time was later removed from the order.
        return Stream.concat(order.getTimes().stream(), byTime.keySet().stream())
                .distinct()
                .sorted()
                .map(time -> {
                    MedicationAdministration administration = byTime.get(time);
                    return administration == null
                            ? new MarResponse.MarDose(time, doseState(order.getStatus(), date.atTime(time), now), null)
                            : new MarResponse.MarDose(time, DoseState.RECORDED, toResponse(administration));
                })
                .toList();
    }

    private MedicationOrder lockOpenOrder(Long orderId) {
        Long admissionId = orderRepository.findAdmissionId(orderId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Medication order not found"));
        // Lock before loading the order, so its status is read after any competing change.
        support.lockActiveAdmission(admissionId);
        MedicationOrder order = orderRepository.findById(orderId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Medication order not found"));
        if (order.getStatus() == MedicationOrderStatus.DISCONTINUED) {
            throw new HmsDomainException(CONFLICT, "This medication order is discontinued");
        }
        return order;
    }

    private boolean isScheduledOn(MedicationOrder order, LocalDate date) {
        return !date.isBefore(order.getStartDate())
                && (order.getEndDate() == null || !date.isAfter(order.getEndDate()));
    }

    private void validateDates(SaveMedicationOrderRequest request) {
        if (request.endDate() != null && request.endDate().isBefore(request.startDate())) {
            throw new HmsDomainException(BAD_REQUEST, "End date cannot be before the start date");
        }
    }

    private void apply(MedicationOrder order, SaveMedicationOrderRequest request) {
        order.setMedicationName(request.medicationName().trim());
        order.setDose(request.dose().trim());
        order.setUnit(request.unit().trim());
        order.setRoute(request.route().trim());
        order.setFrequency(request.frequency().trim());
        order.setStartDate(request.startDate());
        order.setEndDate(request.endDate());
        order.setInstructions(TextValues.trimToNull(request.instructions()));
        order.getTimes().clear();
        if (request.times() != null) {
            order.getTimes().addAll(new TreeSet<>(request.times()));
        }
    }

    private Map<String, Object> snapshot(MedicationOrder order) {
        return Map.of(
                "medication", describe(order),
                "route", order.getRoute(),
                "frequency", order.getFrequency(),
                "times", order.getTimes().stream().sorted().map(LocalTime::toString).toList(),
                "status", order.getStatus().name());
    }

    private String describe(MedicationOrder order) {
        return order.getMedicationName() + " " + order.getDose() + " " + order.getUnit();
    }

    private MedicationOrderResponse toResponse(MedicationOrder order) {
        return new MedicationOrderResponse(
                order.getId(),
                order.getAdmission().getId(),
                order.getMedicationName(),
                order.getDose(),
                order.getUnit(),
                order.getRoute(),
                order.getFrequency(),
                order.getTimes().stream().sorted().toList(),
                order.getStartDate(),
                order.getEndDate(),
                order.getInstructions(),
                order.getPrescribingDoctor().getId(),
                PersonNames.of(order.getPrescribingDoctor().getEmployee()),
                order.getStatus(),
                order.getCreatedAt()
        );
    }

    private MedicationAdministrationResponse toResponse(MedicationAdministration administration) {
        return new MedicationAdministrationResponse(
                administration.getId(),
                administration.getMedicationOrder().getId(),
                describe(administration.getMedicationOrder()),
                administration.getDoseDate(),
                administration.getScheduledTime(),
                administration.getStatus(),
                administration.getAdministeredAt(),
                administration.getNotes(),
                administration.getAdministeredBy().getId(),
                PersonNames.of(administration.getAdministeredBy())
        );
    }
}
