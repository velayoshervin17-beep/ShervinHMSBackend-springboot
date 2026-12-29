package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.entity.*;
import com.shervin_hms_project.hms.entity.NursingTaskRecord;
import com.shervin_hms_project.hms.enums.*;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.*;
import com.shervin_hms_project.hms.repository.NursingTaskRecordRepository;
import com.shervin_hms_project.hms.service.admission.BedAvailability;
import com.shervin_hms_project.hms.util.NursingSchedule;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.temporal.ChronoUnit;
import java.util.ArrayList;
import java.util.Comparator;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Optional;
import java.util.Set;

/**
 * A full sample record for Liza Bautista, the patient {@link DemoDataSeeder} registers: three earlier admissions and a
 * current one, each with its own notes, vital signs, medication, nurses and treatment plan.
 *
 * <p>Runs once per database, also on one that already has the test data. It saves straight to the tables because the
 * services only record what happens now, and this is history. What is already on her record stays: an admission that is
 * open is filled in, not replaced, and a list that already has entries is left alone.</p>
 */
@Component
@Order(3)
@ConditionalOnProperty(name = "app.seed.demo.enabled", havingValue = "true")
@RequiredArgsConstructor
public class LizaRecordSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(LizaRecordSeeder.class);
    private static final String SEEDER = "LIZA_BAUTISTA_RECORD";
    private static final int HOURS_BETWEEN_VITALS = 4;

    private final SeedHistoryRepository seedHistoryRepository;
    private final UserRepository userRepository;
    private final PatientRepository patientRepository;
    private final PatientAllergyRepository allergyRepository;
    private final PatientFlagRepository flagRepository;
    private final MedicalHistoryRepository medicalHistoryRepository;
    private final ClinicalRecordRepository clinicalRecordRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final BedRepository bedRepository;
    private final BedAvailability bedAvailability;
    private final AdmissionRepository admissionRepository;
    private final AdmissionRequestRepository admissionRequestRepository;
    private final BedAssignmentRepository bedAssignmentRepository;
    private final NurseAssignmentRepository nurseAssignmentRepository;
    private final DischargeRepository dischargeRepository;
    private final VitalSignRepository vitalSignRepository;
    private final CareActivityRepository careActivityRepository;
    private final TreatmentPlanRepository treatmentPlanRepository;
    private final TreatmentPlanItemRepository treatmentPlanItemRepository;
    private final MedicationOrderRepository medicationOrderRepository;
    private final MedicationAdministrationRepository medicationAdministrationRepository;
    private final NursingCarePlanRepository nursingCarePlanRepository;
    private final NursingTaskRepository nursingTaskRepository;
    private final NursingTaskRecordRepository nursingTaskRecordRepository;
    private final PatientAlertRepository patientAlertRepository;
    private final TransactionTemplate transaction;
    private final JdbcTemplate jdbc;

    @Value("${spring.datasource.url}")
    private String databaseUrl;

    /** The people named on the record. */
    private record Staff(DoctorProfile doctor, User doctorUser, List<NurseProfile> nurses, List<User> nurseUsers,
                         User admissionStaff, User supervisor) {

        User nurseUser(int turn) {
            return nurseUsers.get(turn % nurseUsers.size());
        }
    }

    private record Reading(int systolic, int diastolic, int heartRate, int respiratoryRate, String temperature,
                           int spo2, int pain) {
    }

    /** lastDay counts from the day of admission, which is 0. Null means the order is open. */
    private record Medication(String name, String dose, String unit, String route, String frequency, List<Integer> hours,
                              int firstDay, Integer lastDay, String instructions) {
    }

    private record PastStay(LocalDateTime admittedAt, LocalDateTime dischargedAt, AdmissionType type, String reason,
                            String diagnosis, String goals, String planInstructions, List<Medication> medications,
                            List<Reading> readings, String admissionNote, String progressNote, String procedureNote,
                            String finalDiagnosis, String homeInstructions, String followUp, String homeMedication) {
    }

    @Override
    public void run(String... args) {
        if (seedHistoryRepository.existsById(SEEDER)) {
            log.info("Liza Bautista's sample record was already added, skipping");
            return;
        }
        DemoDataSeeder.requireLocalDatabase(databaseUrl);
        transaction.executeWithoutResult(status -> {
            Optional<Patient> liza = patientRepository.findAll().stream()
                    .filter(patient -> "Liza".equalsIgnoreCase(patient.getFirstName())
                            && "Bautista".equalsIgnoreCase(patient.getLastName()))
                    .min(Comparator.comparing(Patient::getId));
            Optional<Staff> staff = findStaff();
            if (liza.isEmpty() || staff.isEmpty()) {
                log.warn("Liza Bautista's sample record needs the patient, an active doctor and an active nurse. Skipping for now");
                return;
            }
            if (!seed(patientRepository.findByIdForUpdate(liza.get().getId()).orElseThrow(), staff.get())) {
                status.setRollbackOnly();
                log.warn("Liza Bautista's sample record needs a free bed. Free one and restart. Skipping for now");
                return;
            }
            seedHistoryRepository.save(new SeedHistory(SEEDER));
            log.info("Liza Bautista's sample record is ready");
        });
    }

    private Optional<Staff> findStaff() {
        List<DoctorProfile> doctors = doctorProfileRepository.findActive().stream()
                .filter(doctor -> account(doctor.getEmployee()).isPresent())
                .sorted(Comparator.comparing(doctor -> !hasEmail(doctor.getEmployee(), "doctor@hms.local")))
                .toList();
        List<NurseProfile> nurses = nurseProfileRepository.findActive().stream()
                .filter(nurse -> account(nurse.getEmployee()).isPresent())
                .sorted(Comparator.comparing(nurse -> !hasEmail(nurse.getEmployee(), "nurse@hms.local")))
                .toList();
        if (doctors.isEmpty() || nurses.isEmpty()) {
            return Optional.empty();
        }
        User doctorUser = account(doctors.getFirst().getEmployee()).orElseThrow();
        return Optional.of(new Staff(doctors.getFirst(), doctorUser, nurses,
                nurses.stream().map(nurse -> account(nurse.getEmployee()).orElseThrow()).toList(),
                userRepository.findByEmail("admission@hms.local").orElse(doctorUser),
                userRepository.findByEmail("supervisor@hms.local").orElse(doctorUser)));
    }

    private Optional<User> account(Employee employee) {
        return userRepository.findByEmployeeIdAndIsActiveTrue(employee.getId());
    }

    private boolean hasEmail(Employee employee, String email) {
        return account(employee).filter(user -> email.equalsIgnoreCase(user.getEmail())).isPresent();
    }

    /** Returns false when no bed is free for her current admission. */
    private boolean seed(Patient liza, Staff staff) {
        List<PastStay> pastStays = pastStays();
        completeProfile(liza, pastStays.getFirst().admittedAt().toLocalDate());
        addMedicalRecord(liza, staff.doctorUser());

        List<Bed> beds = bedRepository.findAllWithRoom().stream()
                .sorted(Comparator.comparing((Bed bed) -> !bed.getRoom().getWard().getName().contains("General"))
                        .thenComparing(Bed::getId))
                .toList();
        if (beds.isEmpty()) {
            return false;
        }
        for (int i = 0; i < pastStays.size(); i++) {
            addPastStay(liza, staff, beds.get(i % beds.size()), pastStays.get(i));
        }
        Optional<Admission> current = currentAdmission(liza, staff, beds);
        current.ifPresent(admission -> fillCurrentStay(admission, staff));
        return current.isPresent();
    }

    // ---- Patient record ----

    private void completeProfile(Patient liza, LocalDate firstAdmission) {
        if (liza.getBloodType() == null) {
            liza.setBloodType("O+");
        }
        if (liza.getEmergencyContact() == null && liza.getEmergencyContactPhone() == null) {
            liza.setEmergencyContact("Ramon Bautista");
            liza.setEmergencyContactPhone("09170000013");
        }
        if (liza.getRegisteredOn().isAfter(firstAdmission)) {
            liza.setRegisteredOn(firstAdmission);
        }
    }

    private void addMedicalRecord(Patient liza, User doctor) {
        if (allergyRepository.findByPatientIdOrderByIdAsc(liza.getId()).isEmpty()) {
            addAllergy(liza, "Penicillin", "Hives, facial swelling", AllergySeverity.SEVERE);
            addAllergy(liza, "Shellfish", "Itching", AllergySeverity.MILD);
        }
        if (flagRepository.findByPatientIdOrderByIdAsc(liza.getId()).stream().allMatch(flag -> flag.getAllergy() != null)) {
            addFlag(liza, PatientFlagType.INFECTION, "Droplet precautions");
            addFlag(liza, PatientFlagType.CONDITION, "Asthma");
        }
        if (medicalHistoryRepository.findByPatientIdOrderByIdAsc(liza.getId()).isEmpty()) {
            addHistory(liza, doctor, MedicalHistoryType.CHRONIC_CONDITION, "Bronchial asthma", "2008", "Uses a controller inhaler daily");
            addHistory(liza, doctor, MedicalHistoryType.SURGERY, "Appendectomy", "2022", "No complications");
            addHistory(liza, doctor, MedicalHistoryType.FAMILY_HISTORY, "Hypertension", null, "Mother");
        }
    }

    private void addAllergy(Patient patient, String allergen, String reaction, AllergySeverity severity) {
        PatientAllergy allergy = allergyRepository.save(PatientAllergy.builder()
                .patient(patient).allergen(allergen).reaction(reaction).severity(severity).active(true).build());
        flagRepository.save(PatientFlag.builder()
                .patient(patient).allergy(allergy).type(PatientFlagType.ALLERGY).label(allergen + " allergy").active(true).build());
    }

    private void addFlag(Patient patient, PatientFlagType type, String label) {
        flagRepository.save(PatientFlag.builder().patient(patient).type(type).label(label).active(true).build());
    }

    private void addHistory(Patient patient, User doctor, MedicalHistoryType type, String condition, String since, String notes) {
        medicalHistoryRepository.save(MedicalHistory.builder()
                .patient(patient).type(type).condition(condition).since(since).notes(notes).recordedBy(doctor).build());
    }

    // ---- Earlier admissions ----

    private List<PastStay> pastStays() {
        Medication paracetamol = new Medication("Paracetamol", "500", "mg", "Oral", "Three times daily", List.of(12, 16, 20), 0, 1, "For pain or fever");
        return List.of(
                new PastStay(LocalDateTime.of(2022, 6, 14, 9, 20), LocalDateTime.of(2022, 6, 17, 14, 0), AdmissionType.EMERGENCY,
                        "Severe right lower abdominal pain with vomiting", "Acute appendicitis",
                        "Remove the source of infection, control pain, return to normal diet.",
                        "Appendectomy on the day of admission. Early walking. Soft diet when tolerated.",
                        List.of(new Medication("Metronidazole", "500", "mg", "IV", "Every 8 hours", List.of(6, 14, 22), 0, 2, "Infuse over 60 minutes"),
                                new Medication("Paracetamol", "500", "mg", "Oral", "Three times daily", List.of(12, 16, 20), 1, 2, "For pain")),
                        List.of(new Reading(124, 80, 102, 20, "38.3", 98, 8), new Reading(120, 78, 96, 18, "37.9", 98, 6),
                                new Reading(118, 76, 88, 18, "37.4", 98, 4), new Reading(116, 74, 80, 16, "36.9", 99, 2)),
                        "Admitted for acute appendicitis. For surgery today.",
                        "Day 2 after surgery. No fever, wound dry, tolerating soft diet.",
                        "Appendectomy done under general anesthesia. No complications.",
                        "Acute appendicitis, resolved after appendectomy", "Keep the wound clean and dry. No heavy lifting for 4 weeks.",
                        "Surgery clinic in 1 week for wound check", "Paracetamol 500 mg as needed for pain"),
                new PastStay(LocalDateTime.of(2025, 3, 8, 10, 5), LocalDateTime.of(2025, 3, 10, 13, 30), AdmissionType.EMERGENCY,
                        "Persistent vomiting and watery stools for 2 days", "Acute gastroenteritis with moderate dehydration",
                        "Correct dehydration and return to normal diet.", "IV fluids, then oral rehydration when vomiting stops. Record intake and output.",
                        List.of(new Medication("Oral rehydration salts", "200", "mL", "Oral", "Three times daily", List.of(12, 16, 20), 0, 1, "After each loose stool"),
                                new Medication("Omeprazole", "40", "mg", "Oral", "Once daily", List.of(6), 1, 1, "Before breakfast")),
                        List.of(new Reading(96, 60, 112, 20, "37.8", 98, 5), new Reading(104, 66, 98, 18, "37.5", 98, 3),
                                new Reading(112, 72, 86, 18, "37.0", 99, 1), new Reading(114, 74, 78, 16, "36.8", 99, 0)),
                        "Admitted for dehydration from acute gastroenteritis. IV fluids started.",
                        "No vomiting overnight. Drinking well. For discharge if stools improve.", null,
                        "Acute gastroenteritis, resolved", "Drink plenty of fluids. Return if vomiting comes back.",
                        "OPD Internal Medicine if symptoms return", "Oral rehydration salts for 2 days"),
                new PastStay(LocalDateTime.of(2026, 8, 20, 10, 40), LocalDateTime.of(2026, 8, 23, 11, 15), AdmissionType.EMERGENCY,
                        "Shortness of breath and wheezing", "Acute asthma exacerbation",
                        "Relieve wheezing and keep oxygen saturation at 95% or higher.", "Nebulize as ordered. Teach inhaler technique before discharge.",
                        List.of(new Medication("Salbutamol nebule", "2.5", "mg", "Inhalation", "Three times daily", List.of(11, 15, 19), 0, 2, null),
                                new Medication("Prednisone", "40", "mg", "Oral", "Once daily", List.of(8), 1, 2, "After breakfast"), paracetamol),
                        List.of(new Reading(130, 84, 114, 28, "37.1", 90, 3), new Reading(126, 80, 104, 24, "37.0", 93, 2),
                                new Reading(120, 78, 92, 20, "36.8", 95, 1), new Reading(118, 76, 82, 18, "36.7", 97, 0)),
                        "Admitted for acute asthma exacerbation after a week of colds. Wheezing on both lungs.",
                        "Improved. Minimal wheezing. Able to finish sentences.", null,
                        "Acute asthma exacerbation, resolved", "Avoid triggers. Use the controller inhaler daily.",
                        "OPD Internal Medicine in 1 week", "Budesonide inhaler twice daily, salbutamol inhaler as needed"));
    }

    private void addPastStay(Patient liza, Staff staff, Bed bed, PastStay stay) {
        LocalDateTime in = stay.admittedAt();
        LocalDateTime out = stay.dischargedAt();
        Admission admission = saveAdmission(Admission.builder()
                .patient(liza).attendingDoctor(staff.doctor()).bed(bed).ward(bed.getRoom().getWard())
                .department(staff.doctor().getEmployee().getDepartment()).status(AdmissionStatus.DISCHARGED).admittedAt(in).dischargedAt(out)
                .type(stay.type()).reason(stay.reason()).provisionalDiagnosis(stay.diagnosis())
                .dischargeReason("Recovered").dischargeAuthorizedBy(staff.admissionStaff()).build());
        addBedStay(admission, bed, in, out, staff.admissionStaff());
        dischargeRepository.save(Discharge.builder()
                .admission(admission).requestingDoctor(staff.doctor()).requestedBy(staff.doctorUser()).requestedAt(out.minusHours(4))
                .diagnosis(stay.finalDiagnosis()).instructions(stay.homeInstructions()).followUp(stay.followUp())
                .medicationInstructions(stay.homeMedication()).dischargeDate(out.toLocalDate()).status(DischargeStatus.COMPLETED)
                .summaryDone(true).reconciliationDone(true).instructionsDone(true).followUpDone(true).clearanceDone(true)
                .approvedBy(staff.admissionStaff()).approvedAt(out).build());

        for (int i = 0; i < 2; i++) {
            NurseProfile nurse = staff.nurses().get(i % staff.nurses().size());
            LocalDateTime from = i == 0 ? in.plusMinutes(20) : in.plusDays(1).with(LocalTime.of(14, 0));
            addNurse(admission, nurse, staff.supervisor(), i == 0 ? "AM" : "PM", from, i == 0 ? in.plusDays(1).with(LocalTime.of(14, 0)) : out);
        }

        LocalDate firstDay = in.toLocalDate();
        addPlan(admission, staff.doctor(), 1, TreatmentPlanStatus.COMPLETED, in.plusMinutes(30), stay.diagnosis(), stay.goals(),
                stay.planInstructions(), "2 to 3 days", firstDay.plusDays(1), "Initial plan");
        for (Medication medication : stay.medications()) {
            addPlanItem(admission, TreatmentPlanItemCategory.MEDICATION, "%s %s %s %s".formatted(medication.name(), medication.dose(),
                            medication.unit(), medication.route()), medication.instructions(), medication.frequency(),
                    firstDay.plusDays(medication.firstDay()), firstDay.plusDays(medication.lastDay()), "Nursing", TreatmentPlanItemStatus.COMPLETED);
        }
        addPlanItem(admission, TreatmentPlanItemCategory.LABORATORY, "Complete blood count", null, "Once", firstDay, firstDay,
                "Laboratory", TreatmentPlanItemStatus.COMPLETED);
        addPlanItem(admission, TreatmentPlanItemCategory.MONITORING, "Vital signs", null, "Every 4 hours", firstDay, out.toLocalDate(),
                "Nursing", TreatmentPlanItemStatus.COMPLETED);
        addMedications(admission, staff, stay.medications(), in, out, MedicationOrderStatus.DISCONTINUED);
        addVitals(admission, staff, stay.readings(), in, out);

        nursingCarePlanRepository.save(NursingCarePlan.builder()
                .admission(admission).careNeed("Patient education").goal("Patient understands home care")
                .intervention("Teach-back on home medication and warning signs").frequency("Before discharge").assignedTo("Assigned nurse")
                .startDate(firstDay).reviewDate(out.toLocalDate()).status(NursingCarePlanStatus.COMPLETED).build());
        addTask(admission, staff, 0, "Discharge teaching", out.minusHours(2), "Once", NursingTaskPriority.ROUTINE,
                NursingTaskStatus.COMPLETED, "Patient repeated the instructions correctly");

        addNote(admission, staff.doctorUser(), ClinicalRecordType.PROGRESS_NOTE, in.plusMinutes(25), stay.admissionNote());
        if (stay.procedureNote() != null) {
            addNote(admission, staff.doctorUser(), ClinicalRecordType.PROCEDURE_NOTE, in.plusHours(6), stay.procedureNote());
        }
        addNote(admission, staff.doctorUser(), ClinicalRecordType.PROGRESS_NOTE, in.plusDays(1).with(LocalTime.of(8, 15)), stay.progressNote());
    }

    // ---- Current admission ----

    /** Her open admission, or a new one started three days ago from her open request when she has one. */
    private Optional<Admission> currentAdmission(Patient liza, Staff staff, List<Bed> beds) {
        List<Admission> admissions = admissionRepository.findByPatientId(liza.getId());
        Optional<Admission> open = admissions.stream().filter(stay -> stay.getStatus() == AdmissionStatus.ADMITTED).findFirst();
        if (open.isPresent()) {
            return open;
        }
        AdmissionRequest request = admissionRequestRepository.findAll().stream()
                .filter(item -> item.getPatient().getId().equals(liza.getId()))
                .filter(item -> item.getStatus() == AdmissionRequestStatus.REQUESTED)
                .max(Comparator.comparing(AdmissionRequest::getId)).orElse(null);
        List<Bed> choices = new ArrayList<>(beds);
        if (request != null && request.getReservedBed() != null) {
            choices.addFirst(request.getReservedBed());
        }
        Bed bed = choices.stream().filter(choice -> isFree(choice, request)).findFirst().orElse(null);
        if (bed == null) {
            return Optional.empty();
        }

        // After her latest discharge, if she has been in since the sample history ends.
        LocalDateTime admittedAt = admissions.stream().map(Admission::getDischargedAt).filter(at -> at != null)
                .map(at -> at.plusMinutes(1)).max(Comparator.naturalOrder())
                .filter(at -> at.isAfter(threeDaysAgo())).orElse(threeDaysAgo());
        Admission admission = saveAdmission(Admission.builder()
                .patient(liza).admissionRequest(request).attendingDoctor(staff.doctor()).bed(bed).ward(bed.getRoom().getWard())
                .department(staff.doctor().getEmployee().getDepartment()).status(AdmissionStatus.ADMITTED).admittedAt(admittedAt)
                .type(AdmissionType.EMERGENCY).reason("Fever and productive cough for 4 days")
                .provisionalDiagnosis("Community-acquired pneumonia").instructions("Droplet precautions. Allergic to penicillin.").build());
        addBedStay(admission, bed, admittedAt, null, staff.admissionStaff());
        if (request != null) {
            if (request.getRequestedAt().isAfter(admittedAt)) {
                request.setRequestedAt(admittedAt.minusHours(1));
            }
            if (request.getDecidedAt() == null || request.getDecidedAt().isAfter(admittedAt)) {
                LocalDateTime decided = admittedAt.minusMinutes(20);
                request.setDecidedAt(decided.isBefore(request.getRequestedAt()) ? request.getRequestedAt() : decided);
            }
            if (request.getDecidedBy() == null) {
                request.setDecidedBy(staff.admissionStaff());
            }
            request.setStatus(AdmissionRequestStatus.FULFILLED);
            request.setReservedBed(null);
        }
        return Optional.of(admission);
    }

    private LocalDateTime threeDaysAgo() {
        return LocalDate.now().minusDays(3).atTime(10, 30);
    }

    private boolean isFree(Bed bed, AdmissionRequest request) {
        try {
            bedAvailability.lockFreeBed(bed.getId(), request == null ? null : request.getId());
            return true;
        } catch (HmsDomainException taken) {
            return false;
        }
    }

    private void fillCurrentStay(Admission admission, Staff staff) {
        Long id = admission.getId();
        LocalDateTime in = admission.getAdmittedAt();
        LocalDateTime now = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        LocalDate firstDay = in.toLocalDate();
        LocalDate today = now.toLocalDate();
        String diagnosis = "Community-acquired pneumonia, right lower lobe";

        if (nurseAssignmentRepository.findByAdmissionIdOrderByAssignedAtDescIdDesc(id).isEmpty()) {
            LocalDateTime handover = in.plusDays(1).with(LocalTime.of(6, 0));
            boolean handedOver = handover.isBefore(now);
            if (handedOver) {
                addNurse(admission, staff.nurses().getLast(), staff.supervisor(), "PM", in.plusMinutes(20), handover);
            }
            addNurse(admission, staff.nurses().getFirst(), staff.supervisor(), "AM", handedOver ? handover : in, null);
        }
        if (treatmentPlanRepository.findByAdmissionIdOrderByVersionDesc(id).isEmpty()) {
            LocalDateTime revised = in.plusDays(1).with(LocalTime.of(9, 0));
            boolean second = revised.isBefore(now);
            addPlan(admission, staff.doctor(), 1, second ? TreatmentPlanStatus.SUPERSEDED : TreatmentPlanStatus.ACTIVE, in, diagnosis,
                    "Resolve infection, maintain oxygenation.", "Start IV antibiotic. Oxygen by nasal cannula as ordered.",
                    "5 to 7 days", firstDay.plusDays(1), "Initial plan");
            if (second) {
                addPlan(admission, staff.doctor(), 2, TreatmentPlanStatus.ACTIVE, revised, diagnosis + "; bronchial asthma",
                        "Resolve infection, keep oxygen saturation at 95% or higher, prevent an asthma attack.",
                        "Continue IV antibiotic. Shift to oral when without fever for 48 hours. Nebulize as ordered.",
                        "5 to 7 days", today.plusDays(1), "Stopped oxygen and added nebulization.");
            }
        }
        if (treatmentPlanItemRepository.findByAdmissionIdOrderByIdAsc(id).isEmpty()) {
            addPlanItem(admission, TreatmentPlanItemCategory.MEDICATION, "Azithromycin 500 mg IV", "See the medication order", "Once daily", firstDay, firstDay.plusDays(4), "Nursing", TreatmentPlanItemStatus.ACTIVE);
            addPlanItem(admission, TreatmentPlanItemCategory.LABORATORY, "CBC, sputum culture", "Repeat CBC on day 3", "Once", firstDay, null, "Laboratory", TreatmentPlanItemStatus.COMPLETED);
            addPlanItem(admission, TreatmentPlanItemCategory.IMAGING, "Chest X-ray PA/lateral", "Compare with the first X-ray", "Once", today, null, "Radiology", TreatmentPlanItemStatus.ACTIVE);
            addPlanItem(admission, TreatmentPlanItemCategory.DIET, "Regular diet, no shellfish", null, "Daily", firstDay, null, "Dietary", TreatmentPlanItemStatus.ACTIVE);
            addPlanItem(admission, TreatmentPlanItemCategory.MONITORING, "Vital signs", "Report oxygen saturation below 94%", "Every 4 hours", firstDay, null, "Nursing", TreatmentPlanItemStatus.ACTIVE);
            addPlanItem(admission, TreatmentPlanItemCategory.NURSING_CARE, "Droplet precautions", "Mask for staff and visitors", "Every shift", firstDay, null, "Nursing", TreatmentPlanItemStatus.ACTIVE);
            addPlanItem(admission, TreatmentPlanItemCategory.FOLLOW_UP, "Physician reassessment", "Decide on IV-to-oral switch", "Once", today.plusDays(1), null, "Attending physician", TreatmentPlanItemStatus.ACTIVE);
        }
        if (medicationOrderRepository.findByAdmissionIdOrderByIdAsc(id).isEmpty()) {
            addMedications(admission, staff, List.of(
                    new Medication("Azithromycin", "500", "mg", "IV", "Once daily", List.of(12), 0, 4, "Infuse over 60 minutes"),
                    new Medication("Paracetamol", "500", "mg", "Oral", "Three times daily", List.of(12, 16, 20), 0, 6, "For fever"),
                    new Medication("Salbutamol nebule", "2.5", "mg", "Inhalation", "Three times daily", List.of(7, 15, 21), 1, null, null),
                    new Medication("Omeprazole", "40", "mg", "Oral", "Once daily", List.of(6), 1, null, "Before breakfast")),
                    in, now, MedicationOrderStatus.ACTIVE);
            addMedications(admission, staff, List.of(
                    new Medication("Oxygen", "2", "L/min", "Inhalation", "Continuous", List.of(), 0, 1, "Nasal cannula")),
                    in, now, MedicationOrderStatus.DISCONTINUED);
        }
        if (vitalSignRepository.findByAdmissionIdOrderByRecordedAtDescIdDesc(id).isEmpty()) {
            addVitals(admission, staff, List.of(
                    new Reading(128, 82, 110, 26, "38.9", 91, 5), new Reading(126, 80, 104, 24, "38.6", 92, 4),
                    new Reading(122, 78, 100, 22, "38.2", 93, 4), new Reading(120, 78, 98, 22, "37.9", 93, 3),
                    new Reading(124, 80, 102, 22, "38.4", 92, 4), new Reading(120, 76, 96, 20, "37.8", 94, 3),
                    new Reading(118, 76, 92, 20, "37.6", 94, 3), new Reading(122, 78, 94, 20, "38.1", 94, 3),
                    new Reading(116, 74, 88, 18, "37.4", 95, 2), new Reading(116, 74, 86, 18, "37.2", 95, 2),
                    new Reading(118, 76, 84, 18, "37.1", 96, 2), new Reading(118, 74, 82, 18, "37.0", 96, 1)), in, now);
        }
        if (nursingCarePlanRepository.findByAdmissionIdOrderByIdAsc(id).isEmpty()) {
            addCarePlan(admission, "Vital signs monitoring", "Changes detected and reported early", "Record vital signs and report readings outside the ordered range", "Every 4 hours", firstDay, today);
            addCarePlan(admission, "Infection control", "No spread to others", "Droplet precautions; educate visitors", "Continuous", firstDay, today);
            addCarePlan(admission, "Breathing support", "Breathes comfortably at rest", "Raise the head of the bed; teach deep breathing and coughing", "Every shift", firstDay, today);
        }
        if (nursingTaskRepository.findByAdmissionIdOrderByDueAtAsc(id).isEmpty()) {
            LocalDateTime nextHour = now.truncatedTo(ChronoUnit.HOURS).plusHours(1);
            addTask(admission, staff, 0, "Vital signs", nextHour, "Every 4 hours", NursingTaskPriority.ROUTINE, NursingTaskStatus.ACTIVE, null);
            addTask(admission, staff, 0, "Droplet precautions", nextHour.plusHours(1), "Every shift", NursingTaskPriority.HIGH, NursingTaskStatus.ACTIVE, null);
            addTask(admission, staff, 0, "Teach inhaler technique", nextHour.plusHours(20), "Once", NursingTaskPriority.ROUTINE, NursingTaskStatus.ACTIVE, null);
            if (in.plusHours(3).isBefore(now)) {
                addTask(admission, staff, 0, "Collect sputum sample", in.plusHours(2), "Once", NursingTaskPriority.HIGH, NursingTaskStatus.COMPLETED, "Sent to the laboratory");
            }
        }
        if (in.plusHours(23).isBefore(now) && patientAlertRepository.findByAdmissionIdOrderByReportedAtDescIdDesc(id).isEmpty()) {
            addResolvedAlert(admission, staff, in.plusHours(21));
        }
        addNote(admission, staff.doctorUser(), ClinicalRecordType.PROGRESS_NOTE, in, "Admitted for community-acquired pneumonia. Started on IV antibiotic, not penicillin because of her allergy.");
        if (in.plusDays(1).with(LocalTime.of(8, 30)).isBefore(now)) {
            addNote(admission, staff.doctorUser(), ClinicalRecordType.PROGRESS_NOTE, in.plusDays(1).with(LocalTime.of(8, 30)), "Day 2. Fever at night. Oxygen saturation better, for oxygen removal. Awaiting sputum culture.");
        }
        if (in.plusDays(2).with(LocalTime.of(8, 10)).isBefore(now)) {
            addNote(admission, staff.doctorUser(), ClinicalRecordType.PROGRESS_NOTE, in.plusDays(2).with(LocalTime.of(8, 10)), "Day 3. Temperature going down, cough less productive. Continue the current plan and repeat the chest X-ray.");
        }
    }

    private void addResolvedAlert(Admission admission, Staff staff, LocalDateTime at) {
        PatientAlert alert = PatientAlert.builder()
                .admission(admission).category(PatientAlertCategory.ABNORMAL_OBSERVATION)
                .description("Temperature 38.4 °C with increased cough").symptoms("Chills, productive cough")
                .vitals("T 38.4, HR 102, SpO₂ 92%").actionsTaken("Rechecked after 30 minutes; informed the supervisor")
                .urgent(false).status(PatientAlertStatus.RESOLVED).reportedAt(at).reportedBy(staff.nurseUser(0))
                .responsibleDoctor(staff.doctor()).build();
        addEvent(alert, at, PatientAlertStatus.NEW, "Reported", staff.nurseUser(0));
        addEvent(alert, at.plusMinutes(7), PatientAlertStatus.ACKNOWLEDGED, "Acknowledged", staff.doctorUser());
        addEvent(alert, at.plusMinutes(25), PatientAlertStatus.UNDER_REVIEW, "Continue the antibiotic. Repeat the temperature in 1 hour.", staff.doctorUser());
        addEvent(alert, at.plusMinutes(95), PatientAlertStatus.RESOLVED, "Temperature down to 37.8 °C", staff.doctorUser());
        patientAlertRepository.save(alert);
    }

    private void addEvent(PatientAlert alert, LocalDateTime at, PatientAlertStatus status, String description, User user) {
        alert.getEvents().add(PatientAlertEvent.builder()
                .alert(alert).eventAt(at).status(status).description(description).performedBy(user).build());
    }

    // ---- Shared by all admissions ----

    private Admission saveAdmission(Admission admission) {
        admission.setAdmissionNo("ADM-TEMP-" + System.nanoTime());
        Admission saved = admissionRepository.saveAndFlush(admission);
        saved.setAdmissionNo("ADM-%d-%05d".formatted(saved.getAdmittedAt().getYear(), saved.getId()));
        return admissionRepository.saveAndFlush(saved);
    }

    private void addBedStay(Admission admission, Bed bed, LocalDateTime from, LocalDateTime to, User by) {
        bedAssignmentRepository.save(BedAssignment.builder()
                .admission(admission).bed(bed).startedAt(from).endedAt(to).reason("Initial bed").assignedBy(by).build());
    }

    private void addNurse(Admission admission, NurseProfile nurse, User by, String shift, LocalDateTime from, LocalDateTime to) {
        nurseAssignmentRepository.save(NurseAssignment.builder()
                .admission(admission).nurseProfile(nurse).assignedBy(by).shift(shift).assignedAt(from).endedAt(to).active(to == null).build());
    }

    private void addPlan(Admission admission, DoctorProfile doctor, int version, TreatmentPlanStatus status, LocalDateTime at,
                         String diagnosis, String goals, String instructions, String duration, LocalDate review, String note) {
        TreatmentPlan plan = treatmentPlanRepository.saveAndFlush(TreatmentPlan.builder()
                .admission(admission).doctorProfile(doctor).version(version).status(status).diagnosis(diagnosis).goals(goals)
                .instructions(instructions).expectedDuration(duration).reviewDate(review).changeNote(note).build());
        jdbc.update("update treatment_plans set created_at = ?, updated_at = ? where id = ?", at, at, plan.getId());
    }

    private void addPlanItem(Admission admission, TreatmentPlanItemCategory category, String description, String instructions,
                             String frequency, LocalDate from, LocalDate to, String responsible, TreatmentPlanItemStatus status) {
        treatmentPlanItemRepository.save(TreatmentPlanItem.builder()
                .admission(admission).category(category).description(description).instructions(instructions).frequency(frequency)
                .startDate(from).endDate(to).responsible(responsible).status(status).build());
    }

    private void addCarePlan(Admission admission, String need, String goal, String intervention, String frequency,
                             LocalDate from, LocalDate today) {
        nursingCarePlanRepository.save(NursingCarePlan.builder()
                .admission(admission).careNeed(need).goal(goal).intervention(intervention).frequency(frequency)
                .assignedTo("Assigned nurse").startDate(from).reviewDate(today.plusDays(1)).status(NursingCarePlanStatus.ACTIVE).build());
    }

    private void addTask(Admission admission, Staff staff, int turn, String task, LocalDateTime due, String frequency,
                         NursingTaskPriority priority, NursingTaskStatus status, String notes) {
        boolean done = status == NursingTaskStatus.COMPLETED;
        // A task with the same name as an order is the task of that order.
        TreatmentPlanItem order = treatmentPlanItemRepository.findByAdmissionIdOrderByIdAsc(admission.getId()).stream()
                .filter(item -> !done && item.getStatus() == TreatmentPlanItemStatus.ACTIVE && item.getDescription().equals(task))
                .findFirst().orElse(null);
        NursingTask saved = nursingTaskRepository.save(NursingTask.builder()
                .admission(admission).treatmentPlanItem(order).task(task).dueAt(due).frequency(frequency)
                .repeatHours(NursingSchedule.repeatHours(frequency)).priority(priority).status(status)
                .notes(order == null ? null : order.getInstructions()).build());
        if (done) {
            nursingTaskRecordRepository.save(NursingTaskRecord.builder()
                    .nursingTask(saved).dueAt(due).done(true).notes(notes).performedAt(due).recordedAt(due).recordedBy(staff.nurseUser(turn)).build());
            addActivity(admission, staff.nurseUser(turn), due, task, notes, CareActivityStatus.COMPLETED);
        }
    }

    private void addNote(Admission admission, User doctor, ClinicalRecordType type, LocalDateTime at, String note) {
        clinicalRecordRepository.save(ClinicalRecord.builder()
                .patient(admission.getPatient()).admission(admission).type(type).note(note).recordedAt(at).author(doctor).build());
    }

    /** Saves the orders and every dose that was due between the two times. The latest half hour is left for the nurse. */
    private void addMedications(Admission admission, Staff staff, List<Medication> medications, LocalDateTime from,
                                LocalDateTime until, MedicationOrderStatus status) {
        LocalDate firstDay = from.toLocalDate();
        for (Medication medication : medications) {
            Set<LocalTime> times = new LinkedHashSet<>(medication.hours().stream().map(hour -> LocalTime.of(hour, 0)).toList());
            LocalDate start = firstDay.plusDays(medication.firstDay());
            LocalDate end = medication.lastDay() == null ? null : firstDay.plusDays(medication.lastDay());
            MedicationOrder order = medicationOrderRepository.saveAndFlush(MedicationOrder.builder()
                    .admission(admission).medicationName(medication.name()).dose(medication.dose()).unit(medication.unit())
                    .route(medication.route()).frequency(medication.frequency()).times(times).startDate(start).endDate(end)
                    .instructions(medication.instructions()).prescribingDoctor(staff.doctor()).status(status).build());
            jdbc.update("update medication_orders set created_at = ?, updated_at = ? where id = ?", from, from, order.getId());

            int turn = 0;
            for (LocalDate day = start; !day.isAfter(until.toLocalDate()) && (end == null || !day.isAfter(end)); day = day.plusDays(1)) {
                for (LocalTime time : times) {
                    LocalDateTime scheduled = day.atTime(time);
                    if (scheduled.isBefore(from) || scheduled.isAfter(until.minusMinutes(30))) {
                        continue;
                    }
                    boolean refused = status == MedicationOrderStatus.ACTIVE && medication.name().equals("Paracetamol") && turn == 4;
                    addDose(admission, order, staff.nurseUser(turn), scheduled, refused);
                    turn++;
                }
            }
        }
    }

    private void addDose(Admission admission, MedicationOrder order, User nurse, LocalDateTime scheduled, boolean refused) {
        LocalDateTime at = scheduled.plusMinutes(8);
        String notes = refused ? "No fever; physician informed" : null;
        medicationAdministrationRepository.save(MedicationAdministration.builder()
                .medicationOrder(order).doseDate(scheduled.toLocalDate()).scheduledTime(scheduled.toLocalTime())
                .status(refused ? MedicationAdministrationStatus.REFUSED : MedicationAdministrationStatus.GIVEN)
                .administeredAt(at).notes(notes).administeredBy(nurse).build());
        addActivity(admission, nurse, at, "Medication %s: %s %s %s".formatted(refused ? "refused" : "administered",
                        order.getMedicationName(), order.getDose(), order.getUnit()), notes,
                refused ? CareActivityStatus.REFUSED : CareActivityStatus.COMPLETED);
    }

    /** One reading every four hours. When the stay is longer than the list, the last reading repeats. */
    private void addVitals(Admission admission, Staff staff, List<Reading> readings, LocalDateTime from, LocalDateTime until) {
        int turn = 0;
        for (LocalDateTime at = from; !at.isAfter(until); at = at.plusHours(HOURS_BETWEEN_VITALS)) {
            Reading reading = readings.get(Math.min(turn, readings.size() - 1));
            User nurse = staff.nurseUser(turn);
            vitalSignRepository.save(VitalSign.builder()
                    .admission(admission).recordedAt(at).systolic(reading.systolic()).diastolic(reading.diastolic())
                    .heartRate(reading.heartRate()).respiratoryRate(reading.respiratoryRate())
                    .temperature(new BigDecimal(reading.temperature())).spo2(reading.spo2()).painScore(reading.pain())
                    .weightKg(turn == 0 ? new BigDecimal("56.4") : null).recordedBy(nurse).build());
            addActivity(admission, nurse, at, "Vital signs recorded", "T %s °C, HR %d, SpO₂ %d%%".formatted(
                    reading.temperature(), reading.heartRate(), reading.spo2()), CareActivityStatus.COMPLETED);
            turn++;
        }
    }

    private void addActivity(Admission admission, User user, LocalDateTime at, String activity, String notes, CareActivityStatus status) {
        careActivityRepository.save(CareActivity.builder()
                .admission(admission).performedBy(user).performedAt(at).activity(activity).notes(notes).status(status).build());
    }
}
