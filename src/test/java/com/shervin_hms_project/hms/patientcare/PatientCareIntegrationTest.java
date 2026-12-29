package com.shervin_hms_project.hms.patientcare;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Room;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.NurseAssignment;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.repository.RoomRepository;
import com.shervin_hms_project.hms.repository.BedRepository;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.AdmissionRepository;
import com.shervin_hms_project.hms.repository.NurseAssignmentRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.request.MockHttpServletRequestBuilder;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.ChronoUnit;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Runs each workflow through the real endpoints. Every test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class PatientCareIntegrationTest {

    private static final String PATIENT = """
            {"firstName":"Ricardo","lastName":"Santos","middleInitial":"M","dateOfBirth":"1959-04-12",
             "sex":"MALE","phone":"0917 555 2184"%s}""";
    private static final String CHECKLIST_DONE = """
            {"summary":true,"reconciliation":true,"instructions":true,"followUp":true,"clearance":true}""";

    private static final String SCHEDULE = """
            {"days":["MON"],"startTime":"08:00","endTime":"12:00","slotMinutes":30}""";

    @Autowired private MockMvc mockMvc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private NurseProfileRepository nurseProfileRepository;
    @Autowired private NurseAssignmentRepository nurseAssignmentRepository;
    @Autowired private AdmissionRepository admissionRepository;
    @Autowired private BedRepository bedRepository;
    @Autowired private WardRepository wardRepository;
    @Autowired private RoomRepository roomRepository;

    private User doctor;
    private User nurse;
    private User supervisor;
    private User admissionStaff;
    private User frontDesk;
    private DoctorProfile doctorProfile;
    private NurseProfile nurseProfile;

    @BeforeEach
    void createStaff() {
        doctor = createUser("DOCTOR");
        nurse = createUser("NURSE");
        supervisor = createUser("SUPERVISOR");
        admissionStaff = createUser("ADMISSION");
        frontDesk = createUser("FRONT_DESK");
        doctorProfile = doctorProfileRepository.save(DoctorProfile.builder()
                .employee(doctor.getEmployee()).build());
        nurseProfile = nurseProfileRepository.save(NurseProfile.builder()
                .employee(nurse.getEmployee()).build());
    }

    @Test
    void frontDeskRegistersAndUpdatesAPatient() throws Exception {
        String created = call(frontDesk, HttpMethod.POST, "/api/patients", PATIENT.formatted(""), 201);
        long id = id(created);
        assertEquals("PT-%06d".formatted(id), read(created, "$.patientNo"));
        assertEquals("Ricardo M. Santos", read(created, "$.fullName"));

        String updated = call(frontDesk, HttpMethod.PUT, "/api/patients/" + id,
                PATIENT.formatted(",\"suffix\":\"Jr.\",\"status\":\"ACTIVE\""), 200);
        assertEquals("Ricardo M. Santos Jr.", read(updated, "$.fullName"));

        String found = call(frontDesk, HttpMethod.GET, "/api/patients?q=" + read(created, "$.patientNo"), null, 200);
        assertEquals(1, (int) read(found, "$.totalItems"));

        call(frontDesk, HttpMethod.POST, "/api/patients", "{\"name\":\"Ricardo Santos\"}", 400);
        call(frontDesk, HttpMethod.GET, "/api/patients/" + id + "/allergies", null, 403);
        call(nurse, HttpMethod.POST, "/api/patients", PATIENT.formatted(""), 403);
    }

    @Test
    void theEmergencyContactHasItsOwnNumber() throws Exception {
        String created = call(frontDesk, HttpMethod.POST, "/api/patients",
                PATIENT.formatted(",\"emergencyContact\":\"Maria Santos\",\"emergencyContactPhone\":\"0918 555 0101\""), 201);
        assertEquals("Maria Santos", read(created, "$.emergencyContact"));
        assertEquals("0918 555 0101", read(created, "$.emergencyContactPhone"));
        assertEquals(0, (int) read(call(frontDesk, HttpMethod.GET, "/api/appointments?patientId=" + id(created), null, 200), "$.totalItems"));
    }

    @Test
    void doctorsWriteClinicalRecordsAndNursesReadThem() throws Exception {
        long admission = admit();
        long patient = admissionRepository.findById(admission).orElseThrow().getPatient().getId();
        String records = "/api/patients/" + patient + "/clinical-records";
        String note = "{\"admissionId\":%d,\"type\":\"PROGRESS_NOTE\",\"note\":\"Afebrile overnight\"}".formatted(admission);

        call(doctor, HttpMethod.POST, records, note, 201);
        call(nurse, HttpMethod.POST, records, note, 403);
        call(doctor, HttpMethod.POST, records, note.replace("Afebrile overnight", " "), 400);
        call(doctor, HttpMethod.POST, "/api/patients/" + registerPatient() + "/clinical-records", note, 400);
        String seen = call(nurse, HttpMethod.GET, records, null, 200);
        assertEquals(1, (int) read(seen, "$.length()"));
        assertEquals("DOCTOR Tester", read(seen, "$[0].author"));
        call(admissionStaff, HttpMethod.GET, records, null, 403);
    }

    @Test
    void anAllergyAndItsTagStayTogether() throws Exception {
        String base = "/api/patients/" + registerPatient();
        String allergy = call(nurse, HttpMethod.POST, base + "/allergies",
                "{\"allergen\":\"Penicillin\",\"reaction\":\"Hives\",\"severity\":\"SEVERE\"}", 201);
        call(nurse, HttpMethod.POST, base + "/flags", "{\"type\":\"FALL\",\"label\":\"High fall risk\"}", 201);

        String flags = call(nurse, HttpMethod.GET, base + "/flags", null, 200);
        assertEquals("Penicillin allergy", read(flags, "$[0].label"));
        assertEquals("High fall risk", read(flags, "$[1].label"));

        call(nurse, HttpMethod.POST, base + "/flags", "{\"type\":\"ALLERGY\",\"label\":\"Sulfa\"}", 400);
        call(nurse, HttpMethod.PUT, base + "/flags/" + read(flags, "$[0].id"),
                "{\"type\":\"FALL\",\"label\":\"x\"}", 409);
        call(nurse, HttpMethod.PUT, base + "/allergies/" + id(allergy),
                "{\"allergen\":\"Penicillin\",\"severity\":\"SEVERE\",\"active\":false}", 200);
        assertEquals(1, (int) read(call(nurse, HttpMethod.GET, base + "/flags", null, 200), "$.length()"));

        String history = call(doctor, HttpMethod.POST, base + "/medical-history",
                "{\"type\":\"CHRONIC_CONDITION\",\"condition\":\"Hypertension\",\"since\":\"2011\"}", 201);
        assertEquals("DOCTOR Tester", read(history, "$.recordedBy"));
    }

    @Test
    void vitalSignsKeepHistoryAndTheLatestReading() throws Exception {
        String base = "/api/admissions/" + admit() + "/vital-signs";
        call(nurse, HttpMethod.GET, base + "/latest", null, 404);
        call(nurse, HttpMethod.POST, base, vitals(140, 88, ",\"painScore\":5,\"weightKg\":72"), 201);
        call(nurse, HttpMethod.POST, base, vitals(130, 80, ""), 201);

        String latest = call(doctor, HttpMethod.GET, base + "/latest", null, 200);
        assertEquals("130/80", read(latest, "$.bloodPressure"));
        assertEquals("NURSE Tester", read(latest, "$.recordedBy"));
        String history = call(doctor, HttpMethod.GET, base, null, 200);
        assertEquals(2, (int) read(history, "$.length()"));
        assertEquals(5, (int) read(history, "$[1].painScore"));

        call(nurse, HttpMethod.POST, base, vitals(80, 120, ""), 400);
        call(nurse, HttpMethod.POST, base, vitals(120, 80, ",\"painScore\":11"), 400);
        call(doctor, HttpMethod.POST, base, vitals(120, 80, ""), 403);
    }

    @Test
    void savingATreatmentPlanKeepsEarlierVersions() throws Exception {
        String base = "/api/admissions/" + admit() + "/treatment-plans";
        call(doctor, HttpMethod.POST, base, "{\"diagnosis\":\"Pneumonia\",\"goals\":\"Resolve infection\"}", 201);
        call(doctor, HttpMethod.POST, base,
                "{\"diagnosis\":\"Pneumonia, improving\",\"reviewDate\":\"2026-12-19\"}", 201);

        String versions = call(nurse, HttpMethod.GET, base, null, 200);
        assertEquals(2, (int) read(versions, "$[0].version"));
        assertEquals("ACTIVE", read(versions, "$[0].status"));
        assertEquals("SUPERSEDED", read(versions, "$[1].status"));
        call(nurse, HttpMethod.POST, base, "{\"diagnosis\":\"x\"}", 403);
        call(doctor, HttpMethod.POST, base, "{\"diagnosis\":\"x\",\"doctorProfileId\":-1}", 400);
    }

    @Test
    void ordersAndActivitiesStayWhenThePlanGetsANewVersion() throws Exception {
        String base = "/api/admissions/" + admit();
        String items = base + "/treatment-plan-items";
        String item = """
                {"category":"MONITORING","description":"Pulse oximetry","startDate":"2026-12-16"%s}""";
        call(doctor, HttpMethod.POST, items, item.formatted(""), 409);
        call(doctor, HttpMethod.POST, base + "/treatment-plans", "{\"diagnosis\":\"Pneumonia\"}", 201);
        call(nurse, HttpMethod.POST, items, item.formatted(""), 403);
        call(doctor, HttpMethod.POST, items, item.formatted(",\"endDate\":\"2026-12-15\""), 400);
        String url = "/api/treatment-plan-items/" + id(call(doctor, HttpMethod.POST, items, item.formatted(""), 201));

        call(nurse, HttpMethod.PUT, url, item.formatted(""), 403);
        call(doctor, HttpMethod.PUT, url, item.formatted(",\"status\":\"ON_HOLD\""), 200);
        call(doctor, HttpMethod.PUT, "/api/treatment-plan-items/-1", item.formatted(""), 404);
        call(doctor, HttpMethod.POST, base + "/treatment-plans", "{\"diagnosis\":\"Pneumonia, improving\"}", 201);
        String saved = call(nurse, HttpMethod.GET, items, null, 200);
        assertEquals(1, (int) read(saved, "$.length()"));
        assertEquals("ON_HOLD", read(saved, "$[0].status"));
        call(admissionStaff, HttpMethod.GET, items, null, 403);
    }

    @Test
    void aScheduledDoseIsRecordedOnce() throws Exception {
        String base = "/api/admissions/" + admit();
        LocalDate yesterday = LocalDate.now().minusDays(1);
        String body = """
                {"medicationName":"Paracetamol","dose":"500","unit":"mg","route":"Oral","frequency":"Every 12 hours",
                 "times":["18:00","06:00"],"startDate":"%s"}""".formatted(yesterday);
        call(nurse, HttpMethod.POST, base + "/medication-orders", body, 403);
        String order = call(doctor, HttpMethod.POST, base + "/medication-orders", body, 201);
        String orderUrl = "/api/medication-orders/" + id(order);

        String dose = """
                {"doseDate":"%1$s","scheduledTime":"%2$s","status":"%3$s","administeredAt":"%1$sT18:10:00"%4$s}""";
        call(nurse, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "07:00", "GIVEN", ""), 400);
        call(nurse, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "18:00", "REFUSED", ""), 400);
        call(doctor, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "18:00", "GIVEN", ""), 403);
        call(nurse, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "18:00", "GIVEN", ""), 201);
        call(nurse, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "18:00", "GIVEN", ""), 409);

        String mar = call(nurse, HttpMethod.GET, base + "/mar?date=" + yesterday, null, 200);
        assertEquals("OVERDUE", read(mar, "$.orders[0].doses[0].state"));
        assertEquals("GIVEN", read(mar, "$.orders[0].doses[1].administration.status"));
        assertEquals("Medication administered: Paracetamol 500 mg",
                read(call(nurse, HttpMethod.GET, base + "/care-activities", null, 200), "$[0].activity"));

        call(doctor, HttpMethod.PATCH, orderUrl + "/status", "{\"status\":\"ON_HOLD\"}", 200);
        call(nurse, HttpMethod.POST, orderUrl + "/administrations", dose.formatted(yesterday, "06:00", "GIVEN", ""), 409);
        call(doctor, HttpMethod.PATCH, orderUrl + "/status", "{\"status\":\"DISCONTINUED\"}", 200);
        call(doctor, HttpMethod.PUT, orderUrl, body, 409);
        assertEquals(1, (int) read(call(nurse, HttpMethod.GET, base + "/medication-administrations", null, 200), "$.length()"));
    }

    @Test
    void completingANursingTaskAddsACareActivity() throws Exception {
        String base = "/api/admissions/" + admit();
        String plan = """
                {"careNeed":"Fall prevention","intervention":"Bed low, rails up","startDate":"2026-12-16"%s}""";
        String carePlan = call(nurse, HttpMethod.POST, base + "/nursing-care-plans", plan.formatted(""), 201);
        assertEquals("COMPLETED", read(call(doctor, HttpMethod.PUT, "/api/nursing-care-plans/" + id(carePlan),
                plan.formatted(",\"status\":\"COMPLETED\""), 200), "$.status"));

        LocalDateTime due = LocalDateTime.now().minusHours(1).truncatedTo(ChronoUnit.MINUTES);
        String task = call(supervisor, HttpMethod.POST, base + "/nursing-tasks", task("Record intake", due, "Once"), 201);
        assertTrue((Boolean) read(task, "$.overdue"));
        assertEquals(List.of(), read(task, "$.nurses"));
        String url = "/api/nursing-tasks/" + id(task);
        call(doctor, HttpMethod.POST, url + "/records", done(task, true, "Done"), 403);
        String done = call(nurse, HttpMethod.POST, url + "/records", done(task, true, "Done"), 201);
        assertEquals("COMPLETED", read(done, "$.status"));
        assertFalse((Boolean) read(done, "$.overdue"));
        assertEquals("NURSE Tester", read(done, "$.lastRecord.recordedBy"));
        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"DISCONTINUED\",\"reason\":\"x\"}", 409);
        assertEquals("Record intake",
                read(call(nurse, HttpMethod.GET, base + "/care-activities", null, 200), "$[0].activity"));
    }

    @Test
    void aRepeatingTaskMovesToItsNextTimeAndCanBeHeldAndDiscontinued() throws Exception {
        String base = "/api/admissions/" + admit();
        LocalDateTime due = LocalDateTime.now().minusHours(9).truncatedTo(ChronoUnit.MINUTES);
        call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", due, "Continuous"), 400);
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", due, "Every 4 hours"), 201);
        String url = "/api/nursing-tasks/" + id(task);

        call(nurse, HttpMethod.POST, url + "/records", done(task, false, ""), 400);
        String next = call(nurse, HttpMethod.POST, url + "/records", done(task, false, "Patient refused"), 201);
        assertEquals(due.plusHours(4), LocalDateTime.parse(read(next, "$.dueAt")));
        assertEquals("ACTIVE", read(next, "$.status"));
        assertFalse((Boolean) read(next, "$.lastRecord.done"));
        call(nurse, HttpMethod.POST, url + "/records", done(task, true, ""), 409);
        next = call(nurse, HttpMethod.POST, url + "/records", done(next, true, ""), 201);
        next = call(nurse, HttpMethod.POST, url + "/records", done(next, true, ""), 201);
        assertEquals(due.plusHours(12), LocalDateTime.parse(read(next, "$.dueAt")));

        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"ON_HOLD\"}", 400);
        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"ON_HOLD\",\"reason\":\"In surgery\"}", 200);
        call(nurse, HttpMethod.POST, url + "/records", done(next, true, ""), 409);
        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"ACTIVE\"}", 200);
        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"DISCONTINUED\",\"reason\":\"Walks alone\"}", 200);
        assertEquals(3, (int) read(call(doctor, HttpMethod.GET, url + "/records", null, 200), "$.length()"));
    }

    @Test
    void theNurseAssignedForTheShiftIsResponsible() throws Exception {
        String base = "/api/admissions/" + admit();
        LocalDateTime tomorrow = LocalDateTime.now().plusDays(1).truncatedTo(ChronoUnit.DAYS);
        call(supervisor, HttpMethod.POST, base + "/nursing-tasks", task("Morning task", tomorrow.plusHours(7), "Once"), 201);
        call(supervisor, HttpMethod.POST, base + "/nursing-tasks", task("Night task", tomorrow.plusHours(23), "Once"), 201);
        String mine = "/api/nursing-tasks?nurseProfileId=" + nurseProfile.getId();
        assertEquals(0, (int) read(call(nurse, HttpMethod.GET, mine, null, 200), "$.length()"));

        call(supervisor, HttpMethod.POST, base + "/nurses",
                "{\"nurseProfileId\":%d,\"shift\":\"AM\"}".formatted(nurseProfile.getId()), 201);
        assertEquals(List.of("Morning task"), read(call(nurse, HttpMethod.GET, mine, null, 200), "$[*].task"));
        String all = call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200);
        assertEquals(List.of("NURSE Tester"), read(all, "$[0].nurses"));
        assertEquals("NT", read(all, "$[1].shift"));
        assertEquals(List.of(), read(all, "$[1].nurses"));
    }

    @Test
    void aTreatmentPlanOrderIsTheSourceOfItsNursingTask() throws Exception {
        String base = "/api/admissions/" + admit();
        String items = base + "/treatment-plan-items";
        call(doctor, HttpMethod.POST, base + "/treatment-plans",
                "{\"diagnosis\":\"Pneumonia\",\"status\":\"ACTIVE\"}", 201);
        String tomorrow = LocalDateTime.now().plusDays(1).toLocalDate().toString();
        String order = "{\"category\":\"%s\",\"description\":\"Vital signs\",\"frequency\":\"%s\",\"startDate\":\""
                + tomorrow + "\",\"startTime\":\"06:00\",\"endDate\":\"" + tomorrow + "\",\"status\":\"%s\"}";
        String item = call(doctor, HttpMethod.POST, items, order.formatted("MONITORING", "Every 12 hours", "ACTIVE"), 201);
        assertTrue((Boolean) read(item, "$.nursingTask"));
        String task = call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200);
        assertEquals(tomorrow + "T06:00:00", read(task, "$[0].dueAt"));
        String url = "/api/nursing-tasks/" + read(task, "$[0].id");
        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"ON_HOLD\",\"reason\":\"x\"}", 409);

        String itemUrl = "/api/treatment-plan-items/" + id(item);
        call(doctor, HttpMethod.PUT, itemUrl, order.formatted("MONITORING", "Every 12 hours", "ON_HOLD"), 200);
        assertEquals("ON_HOLD", read(call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200), "$[0].status"));
        call(doctor, HttpMethod.PUT, itemUrl, order.formatted("MONITORING", "Every 12 hours", "ACTIVE"), 200);
        String body = "{\"byMe\":true,\"dueAt\":\"%sT%s:00\",\"done\":true,\"performedAt\":\"" + LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES) + "\"}";
        assertEquals(tomorrow + "T18:00:00",
                read(call(nurse, HttpMethod.POST, url + "/records", body.formatted(tomorrow, "06:00"), 201), "$.dueAt"));
        // The next time is after the order's last day.
        assertEquals("COMPLETED",
                read(call(nurse, HttpMethod.POST, url + "/records", body.formatted(tomorrow, "18:00"), 201), "$.status"));
        call(doctor, HttpMethod.PUT, itemUrl, order.formatted("MONITORING", "Every 12 hours", "ACTIVE"), 200);
        assertEquals("COMPLETED", read(call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200), "$[0].status"));

        String diet = call(doctor, HttpMethod.POST, items, order.formatted("DIET", "Daily", "ACTIVE"), 201);
        assertFalse((Boolean) read(diet, "$.nursingTask"));
        String add = "/api/treatment-plan-items/" + id(diet) + "/nursing-task";
        call(nurse, HttpMethod.POST, add, null, 403);
        call(doctor, HttpMethod.POST, add, null, 200);
        call(doctor, HttpMethod.POST, add, null, 409);
        call(doctor, HttpMethod.POST, items, order.formatted("MONITORING", "Continuous", "ACTIVE"), 400);
    }

    private String task(String name, LocalDateTime due, String frequency) {
        return "{\"task\":\"%s\",\"dueAt\":\"%s\",\"frequency\":\"%s\"}".formatted(name, due, frequency);
    }

    private String done(String task, boolean done, String notes) {
        return record(LocalDateTime.parse(read(task, "$.dueAt")), done, done ? LocalDateTime.now() : null, notes);
    }

    /** Most tests record for patients nobody is assigned to, so they say that the signed-in user did it. */
    private String record(LocalDateTime due, boolean done, LocalDateTime performedAt, String notes) {
        return byMe(unsigned(due, done, performedAt, notes));
    }

    private String unsignedDone(String task, boolean done, String notes) {
        return unsigned(LocalDateTime.parse(read(task, "$.dueAt")), done, done ? LocalDateTime.now() : null, notes);
    }

    private String unsigned(LocalDateTime due, boolean done, LocalDateTime performedAt, String notes) {
        return "{\"dueAt\":\"%s\",\"done\":%s,\"performedAt\":%s,\"notes\":\"%s\"}"
                .formatted(due, done, performedAt == null ? null : "\"" + performedAt + "\"", notes);
    }

    private String byMe(String record) {
        return record.replace("{", "{\"byMe\":true,");
    }

    private String by(NurseProfile other, String record) {
        return record.replace("{", "{\"nurseProfileId\":" + other.getId() + ",");
    }

    private NurseProfile createNurse(String firstName) {
        Employee employee = createUser("NURSE").getEmployee();
        employee.setFirstName(firstName);
        return nurseProfileRepository.save(NurseProfile.builder().employee(employeeRepository.save(employee)).build());
    }

    private void assign(String base, NurseProfile profile) throws Exception {
        call(supervisor, HttpMethod.POST, base + "/nurses", "{\"nurseProfileId\":%d}".formatted(profile.getId()), 201);
    }

    private String entry(String task, String record) {
        return "{\"taskId\":" + id(task) + "," + record.substring(1);
    }

    private List<LocalDateTime> times(String task) {
        List<String> times = read(task, "$.times");
        return times.stream().map(LocalDateTime::parse).toList();
    }

    /** Every 4 hours, first due 9 hours ago, so three times have passed. */
    private String taskWithThreePastTimes(String base, LocalDateTime due) throws Exception {
        return call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", due, "Every 4 hours"), 201);
    }

    private LocalDateTime hoursAgo(int hours) {
        return LocalDateTime.now().minusHours(hours).truncatedTo(ChronoUnit.MINUTES);
    }

    @Test
    void everyPastTimeStaysOpenUntilItIsRecordedInAnyOrder() throws Exception {
        LocalDateTime due = hoursAgo(9);
        String task = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        assertEquals(List.of(due, due.plusHours(4), due.plusHours(8)), times(task).subList(0, 3));
        String url = "/api/nursing-tasks/" + id(task) + "/records";

        String after = call(nurse, HttpMethod.POST, url, record(due.plusHours(4), true, LocalDateTime.now(), ""), 201);
        assertEquals(List.of(due, due.plusHours(8)), times(after).subList(0, 2));
        assertTrue((Boolean) read(after, "$.overdue"));
        call(nurse, HttpMethod.POST, url, record(due.plusHours(4), true, LocalDateTime.now(), ""), 409);
        call(nurse, HttpMethod.POST, url, record(due.plusHours(1), true, LocalDateTime.now(), ""), 409);
    }

    @Test
    void onlyTheNextOfTheLaterTimesCanBeRecorded() throws Exception {
        String base = "/api/admissions/" + admit();
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Check drip", hoursAgo(1), "Every hour"), 201);
        long later = times(task).stream().filter(time -> time.isAfter(LocalDateTime.now())).count();
        assertTrue(later <= 1, task);
    }

    @Test
    void theTimeDoneIsKeptApartFromTheTimeItWasEntered() throws Exception {
        String base = "/api/admissions/" + admit();
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);
        String url = "/api/nursing-tasks/" + id(task) + "/records";
        LocalDateTime due = LocalDateTime.parse(read(task, "$.dueAt"));
        call(nurse, HttpMethod.POST, url, record(due, true, null, ""), 400);
        call(nurse, HttpMethod.POST, url, record(due, true, LocalDateTime.now().plusHours(1), ""), 400);
        call(nurse, HttpMethod.POST, url, record(due, true, LocalDateTime.now().minusDays(2), ""), 400);

        LocalDateTime performed = LocalDateTime.now().truncatedTo(ChronoUnit.MINUTES);
        String saved = call(nurse, HttpMethod.POST, url, record(due, true, performed, ""), 201);
        assertEquals(performed, LocalDateTime.parse(read(saved, "$.lastRecord.performedAt")));
        String activities = call(nurse, HttpMethod.GET, base + "/care-activities", null, 200);
        assertEquals(performed, LocalDateTime.parse(read(activities, "$[0].performedAt")));
    }

    @Test
    void aTimeThatPassedCanStillBeRecordedAfterTheTaskIsHeldOrDiscontinued() throws Exception {
        LocalDateTime due = hoursAgo(9);
        String task = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        String url = "/api/nursing-tasks/" + id(task);
        String held = call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"ON_HOLD\",\"reason\":\"In surgery\"}", 200);
        assertEquals(List.of(due, due.plusHours(4), due.plusHours(8)), times(held));
        call(nurse, HttpMethod.POST, url + "/records", record(due, true, LocalDateTime.now(), ""), 201);
        call(nurse, HttpMethod.POST, url + "/records", record(due.plusHours(12), true, LocalDateTime.now(), ""), 409);

        call(nurse, HttpMethod.PATCH, url + "/status", "{\"status\":\"DISCONTINUED\",\"reason\":\"Walks alone\"}", 200);
        String after = call(nurse, HttpMethod.POST, url + "/records", record(due.plusHours(4), true, LocalDateTime.now(), ""), 201);
        assertEquals("DISCONTINUED", read(after, "$.status"));
        assertEquals(List.of(due.plusHours(8)), times(after));
    }

    @Test
    void aTaskIsFinishedOnlyWhenItsLastTimesAreRecorded() throws Exception {
        String base = "/api/admissions/" + admit();
        LocalDateTime due = LocalDateTime.now().minusDays(1).truncatedTo(ChronoUnit.DAYS).plusHours(1);
        String body = task("Weigh patient", due, "Every 12 hours").replace("}", ",\"endsOn\":\"" + due.toLocalDate() + "\"}");
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", body, 201);
        assertEquals(List.of(due, due.plusHours(12)), times(task));
        String url = "/api/nursing-tasks/" + id(task) + "/records";
        String first = call(nurse, HttpMethod.POST, url, record(due, false, null, "Asleep"), 201);
        assertEquals("ACTIVE", read(first, "$.status"));
        String last = call(nurse, HttpMethod.POST, url, record(due.plusHours(12), false, null, "Asleep"), 201);
        assertEquals("COMPLETED", read(last, "$.status"));
        assertEquals(List.of(), times(last));
    }

    @Test
    void extendingAFinishedOrderStartsItsTaskAgain() throws Exception {
        String base = "/api/admissions/" + admit();
        call(doctor, HttpMethod.POST, base + "/treatment-plans", "{\"diagnosis\":\"Pneumonia\",\"status\":\"ACTIVE\"}", 201);
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        String order = "{\"category\":\"MONITORING\",\"description\":\"Weigh\",\"frequency\":\"Daily\",\"startDate\":\"" + tomorrow
                + "\",\"startTime\":\"06:00\",\"endDate\":\"%s\",\"status\":\"ACTIVE\"}";
        String item = call(doctor, HttpMethod.POST, base + "/treatment-plan-items", order.formatted(tomorrow), 201);
        String task = "/api/nursing-tasks/" + read(call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200), "$[0].id");
        String done = call(nurse, HttpMethod.POST, task + "/records", record(tomorrow.atTime(6, 0), true, LocalDateTime.now(), ""), 201);
        assertEquals("COMPLETED", read(done, "$.status"));

        call(doctor, HttpMethod.PUT, "/api/treatment-plan-items/" + id(item), order.formatted(tomorrow.plusDays(1)), 200);
        String again = call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200);
        assertEquals("ACTIVE", read(again, "$[0].status"));
        assertEquals(tomorrow.plusDays(1).atTime(6, 0), LocalDateTime.parse(read(again, "$[0].dueAt")));
    }

    @Test
    void aStoppedOrderKeepsTheTimesNobodyRecorded() throws Exception {
        String base = "/api/admissions/" + admit();
        call(doctor, HttpMethod.POST, base + "/treatment-plans", "{\"diagnosis\":\"Pneumonia\",\"status\":\"ACTIVE\"}", 201);
        LocalDateTime due = hoursAgo(0).minusMinutes(1);
        String order = "{\"category\":\"NURSING_CARE\",\"description\":\"Change dressing\",\"frequency\":\"Once\",\"startDate\":\""
                + due.toLocalDate() + "\",\"startTime\":\"" + due.toLocalTime() + "\",\"status\":\"%s\"}";
        String item = "/api/treatment-plan-items/" + id(call(doctor, HttpMethod.POST, base + "/treatment-plan-items", order.formatted("ACTIVE"), 201));
        call(doctor, HttpMethod.PUT, item, order.formatted("DISCONTINUED"), 200);
        assertEquals(due.withSecond(0), LocalDateTime.parse(read(call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200), "$[0].times[0]")));

        call(doctor, HttpMethod.PUT, item, order.formatted("ACTIVE"), 200);
        String active = call(nurse, HttpMethod.GET, base + "/nursing-tasks", null, 200);
        assertEquals(1, (int) read(active, "$[0].times.length()"));
        String task = "/api/nursing-tasks/" + read(active, "$[0].id") + "/records";
        assertEquals("COMPLETED", read(call(nurse, HttpMethod.POST, task, record(due, true, LocalDateTime.now(), ""), 201), "$.status"));
    }

    @Test
    void severalTasksAreRecordedTogetherOrNotAtAll() throws Exception {
        LocalDateTime due = hoursAgo(9);
        String one = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        String two = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        String good = record(due, true, LocalDateTime.now(), "");
        String url = "/api/nursing-tasks/records";
        String several = "{\"entries\":[%s,%s,%s]}";
        call(doctor, HttpMethod.POST, url, "{\"entries\":[" + entry(one, good) + "]}", 403);
        call(nurse, HttpMethod.POST, url, "{\"entries\":[]}", 400);

        String refused = call(nurse, HttpMethod.POST, url,
                several.formatted(entry(two, good), entry(one, good), entry(one, record(due.plusHours(4), false, null, ""))), 400);
        assertTrue(refused.contains("Nothing was saved. Ricardo M. Santos, Turn patient, "), refused);

        // A refused request is rolled back, but this test shares one transaction, so it goes on with new tasks.
        one = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        two = taskWithThreePastTimes("/api/admissions/" + admit(), due);
        String records = "/api/nursing-tasks/" + id(two) + "/records";
        String saved = call(nurse, HttpMethod.POST, url,
                several.formatted(entry(two, good), entry(one, record(due.plusHours(4), false, null, "Asleep")), entry(one, good)), 200);
        assertEquals(2, (int) read(saved, "$.length()"));
        assertEquals(1, (int) read(call(nurse, HttpMethod.GET, records, null, 200), "$.length()"));
        assertEquals(2, (int) read(call(nurse, HttpMethod.GET, "/api/nursing-tasks/" + id(one) + "/records", null, 200), "$.length()"));
    }

    @Test
    void someoneNotAssignedToThePatientSaysWhoDidTheTask() throws Exception {
        String base = "/api/admissions/" + admit();
        assign(base, createNurse("Nina"));
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);
        assertEquals(List.of("Nina Tester"), read(task, "$.assignedNurses[*].name"));
        String url = "/api/nursing-tasks/" + id(task) + "/records";
        String record = unsigned(LocalDateTime.parse(read(task, "$.dueAt")), true, LocalDateTime.now(), "");

        String refused = call(nurse, HttpMethod.POST, url, record, 400);
        assertTrue(refused.contains("Choose who did this task"), refused);
        assertEquals(0, (int) read(call(nurse, HttpMethod.GET, url, null, 200), "$.length()"));

        String saved = call(nurse, HttpMethod.POST, url, byMe(record), 201);
        assertEquals("NURSE Tester", read(saved, "$.lastRecord.nurse"));
        assertEquals("NURSE Tester", read(saved, "$.lastRecord.recordedBy"));
    }

    @Test
    void theNurseWhoDidTheTaskIsKeptApartFromWhoEnteredIt() throws Exception {
        String base = "/api/admissions/" + admit();
        NurseProfile nina = createNurse("Nina");
        assign(base, nina);
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);

        String saved = call(nurse, HttpMethod.POST, "/api/nursing-tasks/" + id(task) + "/records", by(nina, unsignedDone(task, true, "")), 201);
        assertEquals("Nina Tester", read(saved, "$.lastRecord.nurse"));
        assertEquals("NURSE Tester", read(saved, "$.lastRecord.recordedBy"));
        assertEquals("Nina Tester", read(call(nurse, HttpMethod.GET, base + "/care-activities", null, 200), "$[0].performedBy"));
    }

    @Test
    void aNurseWithoutAUserAccountIsNamedInTheCareActivity() throws Exception {
        String base = "/api/admissions/" + admit();
        NurseProfile nina = nurseProfileRepository.save(NurseProfile.builder().employee(employeeRepository.save(Employee.builder()
                .firstName("Nina").lastName("Cruz").employmentStatus("ACTIVE").build())).build());
        assign(base, nina);
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);
        call(nurse, HttpMethod.POST, "/api/nursing-tasks/" + id(task) + "/records", by(nina, unsignedDone(task, true, "On left side")), 201);
        String activities = call(nurse, HttpMethod.GET, base + "/care-activities", null, 200);
        assertEquals("NURSE Tester", read(activities, "$[0].performedBy"));
        assertEquals("Nurse: Nina Cruz. On left side", read(activities, "$[0].notes"));
    }

    @Test
    void onlyANurseOfThePatientCanBeNamed() throws Exception {
        String base = "/api/admissions/" + admit();
        NurseProfile nina = createNurse("Nina");
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);
        String url = "/api/nursing-tasks/" + id(task) + "/records";
        call(nurse, HttpMethod.POST, url, by(nina, unsignedDone(task, true, "")), 400);

        // The nurse of a shift that just ended can still have written something down.
        assign(base, nina);
        NurseAssignment ended = nurseAssignmentRepository.findByNurseProfileIdAndActiveTrue(nina.getId()).getFirst();
        ended.setActive(false);
        ended.setEndedAt(LocalDateTime.now().minusDays(2));
        nurseAssignmentRepository.saveAndFlush(ended);
        call(nurse, HttpMethod.POST, url, by(nina, unsignedDone(task, true, "")), 400);
        ended.setEndedAt(LocalDateTime.now().minusHours(2));
        nurseAssignmentRepository.saveAndFlush(ended);
        assertEquals("Nina Tester", read(call(nurse, HttpMethod.POST, url, by(nina, unsignedDone(task, true, "")), 201), "$.lastRecord.nurse"));
    }

    @Test
    void theAssignedNurseIsNotAskedWhoDidIt() throws Exception {
        String base = "/api/admissions/" + admit();
        assign(base, nurseProfile);
        String task = call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", hoursAgo(1), "Once"), 201);
        String saved = call(nurse, HttpMethod.POST, "/api/nursing-tasks/" + id(task) + "/records", unsignedDone(task, true, ""), 201);
        assertEquals("NURSE Tester", read(saved, "$.lastRecord.nurse"));
    }

    @Test
    void severalTasksKeepTheNurseOfEachPatient() throws Exception {
        String base = "/api/admissions/" + admit();
        NurseProfile nina = createNurse("Nina");
        assign(base, nina);
        LocalDateTime due = hoursAgo(9);
        String task = taskWithThreePastTimes(base, due);
        String record = unsigned(due, true, LocalDateTime.now(), "");
        String url = "/api/nursing-tasks/records";
        String refused = call(nurse, HttpMethod.POST, url, "{\"entries\":[" + entry(task, record) + "]}", 400);
        assertTrue(refused.contains("Choose who did this task"), refused);
        String saved = call(nurse, HttpMethod.POST, url, "{\"entries\":[" + entry(task, by(nina, record)) + "]}", 200);
        assertEquals("Nina Tester", read(saved, "$[0].lastRecord.nurse"));
        assertEquals("NURSE Tester", read(saved, "$[0].lastRecord.recordedBy"));
    }

    @Test
    void theShiftListHoldsEveryDueTimeOfTheShiftForTheNursesPatients() throws Exception {
        long admission = admit();
        long patient = admissionRepository.findById(admission).orElseThrow().getPatient().getId();
        String base = "/api/admissions/" + admission;
        LocalDate tomorrow = LocalDate.now().plusDays(1);
        call(nurse, HttpMethod.POST, "/api/patients/" + patient + "/allergies", "{\"allergen\":\"Penicillin\",\"severity\":\"SEVERE\"}", 201);
        call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Vital signs", tomorrow.atTime(4, 0), "Every 4 hours"), 201);
        call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Change dressing", tomorrow.atTime(9, 0), "Once"), 201);
        String url = "/api/nursing-tasks/shift-list?nurseProfileId=" + nurseProfile.getId() + "&date=%s&shift=%s";
        assertEquals(0, (int) read(call(nurse, HttpMethod.GET, url.formatted(tomorrow, "AM"), null, 200), "$.patients.length()"));

        call(supervisor, HttpMethod.POST, base + "/nurses", "{\"nurseProfileId\":%d}".formatted(nurseProfile.getId()), 201);
        String list = call(nurse, HttpMethod.GET, url.formatted(tomorrow, "AM"), null, 200);
        assertEquals("NURSE Tester", read(list, "$.nurse"));
        assertEquals("Ricardo M. Santos", read(list, "$.patients[0].patientName"));
        assertEquals(List.of("Penicillin"), read(list, "$.patients[0].allergies"));
        assertEquals(List.of("Vital signs", "Change dressing", "Vital signs"), read(list, "$.patients[0].tasks[*].task"));
        assertEquals(List.of(tomorrow + "T08:00:00", tomorrow + "T09:00:00", tomorrow + "T12:00:00"),
                read(list, "$.patients[0].tasks[*].dueAt"));
        // The night shift ends on the next day.
        assertEquals(List.of(tomorrow.plusDays(1) + "T00:00:00", tomorrow.plusDays(1) + "T04:00:00"),
                read(call(nurse, HttpMethod.GET, url.formatted(tomorrow, "NT"), null, 200), "$.patients[0].tasks[*].dueAt"));
        call(nurse, HttpMethod.GET, url.formatted(tomorrow, "XX"), null, 400);
        call(nurse, HttpMethod.GET, url.formatted(tomorrow.plusDays(30), "AM"), null, 400);
        call(frontDesk, HttpMethod.GET, url.formatted(tomorrow, "AM"), null, 403);
    }

    @Test
    void theShiftListNamesWhatEarlierShiftsDidNotRecord() throws Exception {
        String base = "/api/admissions/" + admit();
        call(supervisor, HttpMethod.POST, base + "/nurses", "{\"nurseProfileId\":%d}".formatted(nurseProfile.getId()), 201);
        LocalDateTime yesterday = LocalDate.now().minusDays(1).atTime(8, 0);
        call(nurse, HttpMethod.POST, base + "/nursing-tasks", task("Change dressing", yesterday, "Once"), 201);
        String list = call(nurse, HttpMethod.GET, "/api/nursing-tasks/shift-list?nurseProfileId=%d&date=%s&shift=NT"
                .formatted(nurseProfile.getId(), LocalDate.now()), null, 200);
        assertEquals(0, (int) read(list, "$.patients[0].tasks.length()"));
        assertEquals(List.of(yesterday + ":00"), read(list, "$.patients[0].earlier[*].dueAt"));
    }

    @Test
    void theNurseOfAnEarlierShiftStillSeesWhatWasNotRecorded() throws Exception {
        String base = "/api/admissions/" + admit();
        LocalDateTime earlier = hoursAgo(9);
        int hour = earlier.getHour();
        String shift = hour >= 6 && hour < 14 ? "AM" : hour >= 14 && hour < 22 ? "PM" : "NT";
        call(supervisor, HttpMethod.POST, base + "/nurses",
                "{\"nurseProfileId\":%d,\"shift\":\"%s\"}".formatted(nurseProfile.getId(), shift), 201);
        call(supervisor, HttpMethod.POST, base + "/nursing-tasks", task("Turn patient", earlier, "Once"), 201);
        assertEquals(List.of("Turn patient"), read(call(nurse, HttpMethod.GET,
                "/api/nursing-tasks?nurseProfileId=" + nurseProfile.getId(), null, 200), "$[*].task"));
    }

    @Test
    void anAlertIsAcknowledgedBeforeItIsResolved() throws Exception {
        String base = "/api/admissions/" + admit() + "/patient-alerts";
        String alert = call(nurse, HttpMethod.POST, base,
                "{\"category\":\"FALL_INJURY\",\"description\":\"Found on floor\",\"urgent\":true}", 201);
        String url = "/api/patient-alerts/" + id(alert);
        assertEquals((int) doctorProfile.getId().longValue(), (int) read(alert, "$.responsibleDoctorId"));

        call(nurse, HttpMethod.POST, url + "/acknowledge", null, 403);
        call(nurse, HttpMethod.POST, url + "/resolve", "{\"note\":\"Done\"}", 409);
        call(supervisor, HttpMethod.POST, url + "/acknowledge", null, 200);
        call(doctor, HttpMethod.POST, url + "/responses", "{\"note\":\"Neuro checks every 2 h\"}", 200);
        String resolved = call(nurse, HttpMethod.POST, url + "/resolve", "{\"note\":\"Checks normal\"}", 200);
        assertEquals("RESOLVED", read(resolved, "$.status"));
        assertEquals(4, (int) read(resolved, "$.events.length()"));
        call(nurse, HttpMethod.POST, url + "/resolve", "{\"note\":\"Again\"}", 409);

        call(nurse, HttpMethod.POST, base, "{\"category\":\"OTHER\",\"description\":\"Second concern\",\"urgent\":false}", 201);
        String mine = "/api/patient-alerts?doctorId=" + doctorProfile.getId();
        assertEquals(2, (int) read(call(doctor, HttpMethod.GET, mine, null, 200), "$.totalItems"));
        String open = call(doctor, HttpMethod.GET, mine + "&status=NEW&status=ACKNOWLEDGED&size=1", null, 200);
        assertEquals(1, (int) read(open, "$.totalItems"));
        assertEquals("Second concern", read(open, "$.items[0].description"));
        assertEquals("A", read(open, "$.items[0].location.bed"));
        call(admissionStaff, HttpMethod.GET, mine, null, 403);
    }

    @Test
    void theDoctorRequestsADischargeAndAdmissionStaffApproveIt() throws Exception {
        long admissionId = admit();
        String base = "/api/admissions/" + admissionId;
        NurseAssignment assignment = nurseAssignmentRepository.save(NurseAssignment.builder()
                .admission(admissionRepository.findById(admissionId).orElseThrow())
                .nurseProfile(nurseProfile).assignedBy(supervisor).build());
        String order = """
                {"diagnosis":"Pneumonia, resolved","instructions":"Rest","dischargeDate":"2026-12-22"}""";

        call(admissionStaff, HttpMethod.POST, base + "/discharge", "{}", 409);
        call(admissionStaff, HttpMethod.PUT, base + "/discharge-order", order, 403);
        assertFalse((Boolean) read(call(admissionStaff, HttpMethod.GET, base, null, 200), "$.dischargeRequested"));
        call(doctor, HttpMethod.PUT, base + "/discharge-order", order, 200);
        assertTrue((Boolean) read(call(admissionStaff, HttpMethod.GET, base, null, 200), "$.dischargeRequested"));
        call(doctor, HttpMethod.PATCH, base + "/discharge-order/checklist", CHECKLIST_DONE, 403);
        call(admissionStaff, HttpMethod.PATCH, base + "/discharge-order/checklist", "{\"summary\":true}", 200);
        call(admissionStaff, HttpMethod.POST, base + "/discharge", "{}", 409);
        String ready = call(admissionStaff, HttpMethod.PATCH, base + "/discharge-order/checklist", CHECKLIST_DONE, 200);
        assertTrue((Boolean) read(ready, "$.readyForApproval"));
        call(doctor, HttpMethod.POST, base + "/discharge", "{}", 403);

        String discharged = call(admissionStaff, HttpMethod.POST, base + "/discharge", "{}", 200);
        assertEquals("DISCHARGED", read(discharged, "$.status"));
        assertFalse((Boolean) read(discharged, "$.dischargeRequested"));
        assertEquals("ADMISSION Tester",
                read(call(doctor, HttpMethod.GET, base + "/discharge-order", null, 200), "$.approvedBy"));
        assertFalse(nurseAssignmentRepository.findById(assignment.getId()).orElseThrow().getActive());

        call(nurse, HttpMethod.POST, base + "/vital-signs", vitals(120, 80, ""), 409);
        call(nurse, HttpMethod.GET, base + "/vital-signs", null, 200);
    }

    @Test
    void aBedAndAPatientHaveOneActiveAdmission() throws Exception {
        long first = registerPatient();
        long second = registerPatient();
        Ward testWard = createWard();
        long ward = testWard.getId();
        long bed = createBed(testWard).getId();
        long otherBed = createBed(testWard).getId();
        assertEquals("The bed is not in this ward", read(call(admissionStaff, HttpMethod.POST, "/api/admissions",
                admission(first, bed, createWard().getId()), 400), "$.message"));
        long admissionId = id(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(first, bed, ward), 201));

        assertEquals("Bed is already occupied by another patient",
                read(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(second, bed, ward), 409), "$.message"));
        assertEquals("Patient already has an active admission",
                read(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(first, otherBed, ward), 409), "$.message"));

        String base = "/api/admissions/" + admissionId;
        call(doctor, HttpMethod.PUT, base + "/discharge-order",
                "{\"diagnosis\":\"Resolved\",\"instructions\":\"Rest\",\"dischargeDate\":\"2026-12-22\"}", 200);
        call(admissionStaff, HttpMethod.PATCH, base + "/discharge-order/checklist", CHECKLIST_DONE, 200);
        call(admissionStaff, HttpMethod.POST, base + "/discharge", "{}", 200);
        assertEquals("Bed is not available",
                read(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(second, bed, ward), 409), "$.message"));
        call(admissionStaff, HttpMethod.PATCH, "/api/beds/" + bed + "/status", "{\"status\":\"AVAILABLE\"}", 200);
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(second, bed, ward), 201);
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(first, otherBed, ward), 201);
    }

    @Test
    void onlyASuperAdminCreatesUserAccounts() throws Exception {
        User superAdmin = createUser("SUPER_ADMIN");
        User admin = createUser("ADMIN");
        String body = "{\"email\":\"new-user@test.local\",\"password\":\"Test-only-1\",\"roleId\":%d}"
                .formatted(roleRepository.findByName("NURSE").orElseThrow().getId());

        assertEquals(401, mockMvc.perform(request(HttpMethod.POST, "/api/auth/register").with(csrf())
                .contentType(MediaType.APPLICATION_JSON).content(body)).andReturn().getResponse().getStatus());
        call(admin, HttpMethod.POST, "/api/auth/register", body, 403);
        assertFalse(userRepository.existsByEmail("new-user@test.local"));
        String created = call(superAdmin, HttpMethod.POST, "/api/auth/register", body, 201);
        assertEquals("NURSE", read(created, "$.role.name"));
        assertFalse(created.contains("Token"));
        call(superAdmin, HttpMethod.POST, "/api/auth/register", body, 409);
    }

    @Test
    void admissionRequestsAndNurseAssignmentsAreSignedByTheSignedInUser() throws Exception {
        String requestBody = "{\"patientId\":%d,\"requestingDoctorId\":%d,\"departmentId\":%d}".formatted(registerPatient(),
                doctorProfile.getId(), departmentRepository.findAll().getFirst().getId());
        call(nurse, HttpMethod.POST, "/api/admission-requests", requestBody, 403);
        String url = "/api/admission-requests/" + id(call(doctor, HttpMethod.POST, "/api/admission-requests", requestBody, 201)) + "/reject";
        String forged = "{\"decidedByUserId\":%d}".formatted(doctor.getId());
        call(doctor, HttpMethod.POST, url, forged, 403);
        assertEquals(admissionStaff.getId().intValue(),
                (int) read(call(admissionStaff, HttpMethod.POST, url, forged, 200), "$.decidedByUserId"));

        String nurses = "/api/admissions/" + admit() + "/nurses";
        String assign = "{\"nurseProfileId\":%d,\"assignedByUserId\":%d}".formatted(nurseProfile.getId(), doctor.getId());
        call(nurse, HttpMethod.POST, nurses, assign, 403);
        String assignment = call(supervisor, HttpMethod.POST, nurses, assign, 201);
        assertEquals(supervisor.getId().intValue(), (int) read(assignment, "$.assignedByUserId"));
        String end = "/api/nurse-assignments/" + id(assignment) + "/end";
        call(doctor, HttpMethod.POST, end, null, 403);
        call(supervisor, HttpMethod.POST, end, null, 200);
        call(createUser("ADMIN"), HttpMethod.POST, nurses, assign, 201);
    }

    @Test
    void doctorsReportAConcernAndAdmissionStaffSeeNoClinicalRecords() throws Exception {
        String base = "/api/admissions/" + admit();
        call(doctor, HttpMethod.POST, base + "/patient-alerts",
                "{\"category\":\"FALL_INJURY\",\"description\":\"Found on floor\",\"urgent\":true}", 201);
        call(admissionStaff, HttpMethod.GET, base, null, 200);
        call(admissionStaff, HttpMethod.GET, base + "/vital-signs", null, 403);
        call(admissionStaff, HttpMethod.GET, base + "/treatment-plans", null, 403);
        call(admissionStaff, HttpMethod.GET, base + "/medication-orders", null, 403);
        call(admissionStaff, HttpMethod.GET, base + "/patient-alerts", null, 403);
        call(frontDesk, HttpMethod.GET, base, null, 403);
    }

    @Test
    void schedulesAndStaffRecordsFollowTheSavedPermissions() throws Exception {
        String schedules = "/api/doctors/" + doctorProfile.getId() + "/schedules";
        call(frontDesk, HttpMethod.GET, schedules, null, 200);
        call(doctor, HttpMethod.GET, schedules, null, 200);
        call(nurse, HttpMethod.GET, schedules, null, 403);
        call(frontDesk, HttpMethod.POST, schedules, SCHEDULE, 403);
        call(createUser("ADMIN"), HttpMethod.POST, schedules, SCHEDULE, 201);
        call(createUser("ADMIN"), HttpMethod.GET, "/api/employees", null, 200);
        call(doctor, HttpMethod.GET, "/api/employees", null, 403);
    }

    private String admission(long patientId, long bedId, long wardId) {
        return "{\"patientId\":%d,\"attendingDoctorId\":%d,\"bedId\":%d,\"wardId\":%d}"
                .formatted(patientId, doctorProfile.getId(), bedId, wardId);
    }

    private Bed createBed(Ward ward) {
        Room room = roomRepository.save(Room.builder().ward(ward).number(UUID.randomUUID().toString().substring(0, 8)).build());
        return bedRepository.save(Bed.builder().room(room).number("A").build());
    }

    private Ward createWard() {
        return wardRepository.save(Ward.builder().name("Test ward " + UUID.randomUUID()).build());
    }

    private long admit() throws Exception {
        long patientId = registerPatient();
        Ward ward = createWard();
        Bed bed = createBed(ward);
        return id(call(admissionStaff, HttpMethod.POST, "/api/admissions", """
                {"patientId":%d,"attendingDoctorId":%d,"bedId":%d,"wardId":%d}"""
                .formatted(patientId, doctorProfile.getId(), bed.getId(), ward.getId()), 201));
    }

    private long registerPatient() throws Exception {
        return id(call(frontDesk, HttpMethod.POST, "/api/patients", PATIENT.formatted(""), 201));
    }

    private String vitals(int systolic, int diastolic, String extra) {
        return """
                {"systolic":%d,"diastolic":%d,"heartRate":98,"respiratoryRate":22,"temperature":38.4,"spo2":92%s}"""
                .formatted(systolic, diastolic, extra);
    }

    private User createUser(String roleName) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").build());
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).build());
    }

    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        MockHttpServletRequestBuilder builder = request(method, url).with(user(UserPrincipal.fromUser(actor))).with(csrf());
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(builder).andReturn().getResponse();
        response.setCharacterEncoding("UTF-8");
        assertEquals(expectedStatus, response.getStatus(), method + " " + url + ": " + response.getContentAsString());
        return response.getContentAsString();
    }

    private long id(String json) {
        return ((Number) read(json, "$.id")).longValue();
    }

    private <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
