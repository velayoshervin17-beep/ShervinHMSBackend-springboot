package com.shervin_hms_project.hms.notification;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.*;
import com.shervin_hms_project.hms.repository.*;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.web.servlet.MockMvc;

import java.time.Duration;
import java.time.LocalDate;
import java.time.OffsetDateTime;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Not @Transactional: listeners run just before a real commit. Everything created is deleted afterwards. */
@SpringBootTest
@AutoConfigureMockMvc
class NotificationHandoverIntegrationTest {

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private NurseProfileRepository nurseProfileRepository;
    @Autowired private BedRepository bedRepository;
    @Autowired private WardRepository wardRepository;
    @Autowired private RoomRepository roomRepository;

    private final List<User> users = new ArrayList<>();
    private Long patientId;
    private Long bedId;
    private Long wardId;

    @AfterEach
    void deleteWhatWasCreated() {
        jdbc.update("delete from patient_alert_events where alert_id in (select a.id from patient_alerts a "
                + "join admissions m on m.id = a.admission_id where m.patient_id = ?)", patientId);
        jdbc.update("delete from patient_alerts where admission_id in (select id from admissions where patient_id = ?)", patientId);
        jdbc.update("delete from bed_assignments where admission_id in (select id from admissions where patient_id = ?)", patientId);
        jdbc.update("delete from admissions where patient_id = ?", patientId);
        jdbc.update("delete from admission_requests where patient_id = ?", patientId);
        jdbc.update("delete from appointments where patient_id = ?", patientId);
        jdbc.update("delete from patients where id = ?", patientId);
        jdbc.update("delete from beds where id = ?", bedId);
        jdbc.update("delete from rooms where ward_id = ?", wardId);
        jdbc.update("delete from wards where id = ?", wardId);
        for (User user : users) {
            jdbc.update("delete from notifications where created_by = ?", user.getId());
        }
        for (User user : users) {
            jdbc.update("delete from users where id = ?", user.getId());
            jdbc.update("delete from employees where id = ?", user.getEmployee().getId());
        }
    }

    @Test
    void eachHandoverTellsTheNextPerson() throws Exception {
        User doctor = createUser("DOCTOR");
        User nurse = createUser("NURSE");
        User supervisor = createUser("SUPERVISOR");
        User frontDesk = createUser("FRONT_DESK");
        Department department = departmentRepository.findAll().getFirst();
        long doctorProfile = doctorProfileRepository.save(DoctorProfile.builder()
                .employee(doctor.getEmployee()).build()).getId();
        long nurseProfile = nurseProfileRepository.save(NurseProfile.builder()
                .employee(nurse.getEmployee()).build()).getId();
        User admissionStaff = createUser("ADMISSION");

        patientId = id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"Ricardo\",\"lastName\":\"Santos\",\"dateOfBirth\":\"1959-04-12\",\"sex\":\"MALE\",\"phone\":\"0917 555 2184\"}", 201));
        String request = "{\"patientId\":%d,\"requestingDoctorId\":%d,\"departmentId\":%d}"
                .formatted(patientId, doctorProfile, department.getId());
        long rejectedId = id(call(doctor, HttpMethod.POST, "/api/admission-requests", request, 201));
        assertLatest(admissionStaff, "ADMISSION_REQUESTED", rejectedId);
        call(admissionStaff, HttpMethod.POST, "/api/admission-requests/" + rejectedId + "/reject", null, 200);
        assertLatest(doctor, "ADMISSION_REQUEST_DECIDED", rejectedId);
        long requestId = id(call(doctor, HttpMethod.POST, "/api/admission-requests", request, 201));

        Ward ward = wardRepository.save(Ward.builder().name("Test ward " + UUID.randomUUID()).build());
        wardId = ward.getId();
        Room room = roomRepository.save(Room.builder().ward(ward).number("1").build());
        bedId = bedRepository.save(Bed.builder().room(room).number("A").build()).getId();
        call(admissionStaff, HttpMethod.PUT, "/api/admission-requests/" + requestId + "/reserved-bed",
                "{\"bedId\":%d}".formatted(bedId), 200);
        assertLatest(doctor, "ADMISSION_REQUEST_DECIDED", rejectedId);

        User admin = createUser("ADMIN");
        call(admin, HttpMethod.POST, "/api/doctors/" + doctorProfile + "/schedules",
                "{\"days\":[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"],\"startTime\":\"08:00\",\"endTime\":\"10:00\",\"slotMinutes\":30,\"active\":true}", 201);
        long appointment = id(call(frontDesk, HttpMethod.POST, "/api/appointments",
                "{\"patientId\":%d,\"doctorProfileId\":%d,\"date\":\"%s\",\"time\":\"08:30\",\"type\":\"CONSULTATION\",\"source\":\"FRONT_DESK\",\"reason\":\"Check-up\"}"
                        .formatted(patientId, doctorProfile, LocalDate.now().plusDays(1)), 201));
        assertLatest(doctor, "APPOINTMENT_BOOKED", appointment);

        long admission = id(call(admissionStaff, HttpMethod.POST, "/api/admissions",
                "{\"patientId\":%d,\"attendingDoctorId\":%d,\"bedId\":%d,\"wardId\":%d,\"admissionRequestId\":%d}"
                        .formatted(patientId, doctorProfile, bedId, wardId, requestId), 201));
        assertLatest(doctor, "PATIENT_ADMITTED", admission);
        call(supervisor, HttpMethod.POST, "/api/admissions/" + admission + "/nurses",
                "{\"nurseProfileId\":%d}".formatted(nurseProfile), 201);
        assertLatest(nurse, "NURSE_ASSIGNED", admission);

        long alert = id(call(nurse, HttpMethod.POST, "/api/admissions/" + admission + "/patient-alerts",
                "{\"category\":\"FALL_INJURY\",\"description\":\"Found on floor\",\"urgent\":true}", 201));
        assertLatest(doctor, "PATIENT_ALERT_REPORTED", alert);
        assertEquals("Found on floor", read(call(doctor, HttpMethod.GET, "/api/patient-alerts/" + alert, null, 200), "$.description"));
        call(frontDesk, HttpMethod.GET, "/api/patient-alerts/" + alert, null, 403);
        call(doctor, HttpMethod.GET, "/api/patient-alerts/999999999", null, 404);
    }

    private void assertLatest(User actor, String type, long referenceId) throws Exception {
        String inbox = call(actor, HttpMethod.GET, "/api/notifications?size=1", null, 200);
        assertEquals(type, read(inbox, "$.items[0].type"));
        assertEquals((int) referenceId, (int) read(inbox, "$.items[0].referenceId"));
        OffsetDateTime createdAt = OffsetDateTime.parse(read(inbox, "$.items[0].createdAt"));
        assertTrue(Duration.between(createdAt, OffsetDateTime.now()).abs().toMinutes() < 2);
    }

    private User createUser(String roleName) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").build());
        User saved = userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).build());
        users.add(saved);
        return saved;
    }

    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        var builder = request(method, url).with(user(UserPrincipal.fromUser(actor))).with(csrf());
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(builder).andReturn().getResponse();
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
