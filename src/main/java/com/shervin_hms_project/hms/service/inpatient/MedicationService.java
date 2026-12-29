package com.shervin_hms_project.hms.service.inpatient;

import com.shervin_hms_project.hms.dto.inpatient.MarResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationAdministrationResponse;
import com.shervin_hms_project.hms.dto.inpatient.MedicationOrderResponse;
import com.shervin_hms_project.hms.dto.inpatient.RecordMedicationAdministrationRequest;
import com.shervin_hms_project.hms.dto.inpatient.SaveMedicationOrderRequest;
import com.shervin_hms_project.hms.dto.inpatient.UpdateMedicationOrderStatusRequest;

import java.time.LocalDate;
import java.util.List;

public interface MedicationService {

    MedicationOrderResponse createOrder(Long admissionId, SaveMedicationOrderRequest request);

    MedicationOrderResponse updateOrder(Long orderId, SaveMedicationOrderRequest request);

    MedicationOrderResponse updateOrderStatus(Long orderId, UpdateMedicationOrderStatusRequest request);

    List<MedicationOrderResponse> getOrders(Long admissionId);

    MedicationAdministrationResponse recordAdministration(Long orderId, RecordMedicationAdministrationRequest request);

    List<MedicationAdministrationResponse> getAdministrationHistory(Long admissionId);

    MarResponse getMar(Long admissionId, LocalDate date);
}
