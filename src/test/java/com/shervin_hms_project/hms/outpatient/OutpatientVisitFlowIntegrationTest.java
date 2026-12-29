package com.shervin_hms_project.hms.outpatient;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Appointment;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.repository.AppointmentRepository;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.UUID;
import java.util.stream.Collectors;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** The OPD track starts from a checked-in appointment and ends with a completed visit. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class OutpatientVisitFlowIntegrationTest {

    private static final String EVERY_DAY = "[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"]";
    private static final String VISITS = "/api/outpatient-visits";

    @Autowired private MockMvc mockMvc;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    private User admin;
    private User doctor;
    private User otherDoctor;
    private User frontDesk;
    private User nurse;
    private long doctorId;
    private long patientId;
    private LocalDate day;

    @BeforeEach
    void setUp() throws Exception {
        day = LocalDate.now().plusDays(1);
        Department department = departmentRepository.save(Department.builder()
                .code("T" + (System.nanoTime() % 100_000_000)).name("Test department").build());
        admin = createUser("ADMIN", null);
        doctor = createUser("DOCTOR", department);
        otherDoctor = createUser("DOCTOR", department);
        frontDesk = createUser("FRONT_DESK", null);
        nurse = createUser("NURSE", null);
        doctorId = doctorProfileRepository.save(DoctorProfile.builder().employee(doctor.getEmployee()).build()).getId();
        doctorProfileRepository.save(DoctorProfile.builder().employee(otherDoctor.getEmployee()).build());
        call(admin, HttpMethod.POST, "/api/doctors/" + doctorId + "/schedules",
                "{\"days\":" + EVERY_DAY + ",\"startTime\":\"08:00\",\"endTime\":\"11:00\",\"slotMinutes\":30}", 201);
        patientId = id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"Ana\",\"lastName\":\"Reyes\",\"dateOfBirth\":\"1990-01-02\",\"sex\":\"FEMALE\",\"phone\":\"0917\"}", 201));
    }

    @Test
    void aVisitStartsFromACheckedInAppointmentAndCompletesWithNotesAndPrescriptions() throws Exception {
        long appointmentId = id(call(frontDesk, HttpMethod.POST, "/api/appointments", booking("08:00"), 201));
        String start = "{\"appointmentId\":" + appointmentId + "}";

        call(doctor, HttpMethod.POST, VISITS, start, 409);
        checkIn(appointmentId);

        String created = call(doctor, HttpMethod.POST, VISITS, start, 201);
        long visitId = id(created);
        assertTrue(((String) read(created, "$.visitNo")).matches("OPD-\\d{4}-\\d{5}"));
        assertEquals("IN_PROGRESS", read(created, "$.status"));
        assertEquals("Ana Reyes", read(created, "$.patientName"));
        assertEquals(doctorId, ((Number) read(created, "$.doctorProfileId")).longValue());
        call(doctor, HttpMethod.POST, VISITS, start, 409);
        call(nurse, HttpMethod.POST, VISITS + "/" + visitId + "/complete", null, 403);

        // Nurses may take OPD vitals, but only a doctor writes notes and prescriptions.
        String vitals = "{\"systolic\":120,\"diastolic\":80,\"heartRate\":72,\"respiratoryRate\":16,"
                + "\"temperature\":36.8,\"spo2\":98,\"painScore\":1,\"weightKg\":62.5,\"notes\":\"Before consult\"}";
        String recorded = call(nurse, HttpMethod.POST, VISITS + "/" + visitId + "/vital-signs", vitals, 201);
        assertEquals("120/80", read(recorded, "$.bloodPressure"));
        assertEquals(1, (int) read(call(doctor, HttpMethod.GET, VISITS + "/" + visitId + "/vital-signs", null, 200), "$.length()"));
        assertNotNull(read(call(doctor, HttpMethod.GET, VISITS + "/" + visitId + "/vital-signs/latest", null, 200), "$.recordedAt"));

        String consultation = "{\"type\":\"CONSULTATION\",\"diagnosis\":\"Acute pharyngitis\",\"plan\":\"Rest and fluids\",\"note\":\"Throat is red, no fever.\"}";
        String prescription = "{\"medicationName\":\"Paracetamol\",\"dose\":\"500\",\"unit\":\"mg\",\"route\":\"Oral\",\"frequency\":\"Every 6 hours\",\"duration\":\"3 days\",\"instructions\":\"After meals\"}";
        call(nurse, HttpMethod.POST, VISITS + "/" + visitId + "/consultations", consultation, 403);
        call(nurse, HttpMethod.POST, VISITS + "/" + visitId + "/prescriptions", prescription, 403);
        String note = call(doctor, HttpMethod.POST, VISITS + "/" + visitId + "/consultations", consultation, 201);
        assertEquals("Acute pharyngitis", read(note, "$.diagnosis"));
        String rx = call(doctor, HttpMethod.POST, VISITS + "/" + visitId + "/prescriptions", prescription, 201);
        assertEquals("Paracetamol", read(rx, "$.medicationName"));

        // Completing needs a note, and only the visit's doctor (or a manager) may complete it.
        long secondAppointment = id(call(frontDesk, HttpMethod.POST, "/api/appointments", booking("08:30"), 201));
        checkIn(secondAppointment);
        long emptyVisit = id(call(doctor, HttpMethod.POST, VISITS, "{\"appointmentId\":" + secondAppointment + "}", 201));
        call(doctor, HttpMethod.POST, VISITS + "/" + emptyVisit + "/complete", null, 409);
        call(otherDoctor, HttpMethod.POST, VISITS + "/" + visitId + "/complete", null, 403);

        String completed = call(doctor, HttpMethod.POST, VISITS + "/" + visitId + "/complete", null, 200);
        assertEquals("COMPLETED", read(completed, "$.status"));
        assertNotNull(read(completed, "$.completedAt"));
        assertEquals("COMPLETED", read(call(doctor, HttpMethod.GET, "/api/appointments/" + appointmentId, null, 200), "$.status"));
        call(doctor, HttpMethod.POST, VISITS + "/" + visitId + "/consultations", consultation, 409);
        call(doctor, HttpMethod.POST, VISITS + "/" + visitId + "/vital-signs", vitals, 409);

        // Look-back history across all OPD visits of this patient.
        String history = call(admin, HttpMethod.GET, "/api/patients/" + patientId + "/outpatient-records", null, 200);
        assertEquals(2, ((java.util.List<?>) read(history, "$.visits")).size());
        assertEquals("Paracetamol", read(history, "$.prescriptions[0].medicationName"));
        assertEquals("Acute pharyngitis", read(history, "$.consultations[0].diagnosis"));
        call(nurse, HttpMethod.GET, "/api/patients/" + patientId + "/outpatient-records", null, 200);
    }

    @Test
    void anUnlinkedGuestCannotStartAnOutpatientVisit() throws Exception {
        String booked = call(null, HttpMethod.POST, "/api/public/booking/appointments", guest(), 201);
        long appointmentId = jdbcAppointmentId((String) read(booked, "$.appointmentNo"));
        checkIn(appointmentId);
        call(doctor, HttpMethod.POST, VISITS, "{\"appointmentId\":" + appointmentId + "}", 409);
    }

    /** Only today's appointments can be checked in through the API; OPD visits need a checked-in appointment. */
    private void checkIn(long appointmentId) {
        Appointment appointment = appointmentRepository.findById(appointmentId).orElseThrow();
        appointment.setStatus(AppointmentStatus.CHECKED_IN);
        appointmentRepository.saveAndFlush(appointment);
    }

    private String booking(String time) {
        return "{\"patientId\":" + patientId + ",\"doctorProfileId\":" + doctorId + ",\"date\":\"" + day
                + "\",\"time\":\"" + time + "\",\"type\":\"CONSULTATION\",\"source\":\"FRONT_DESK\",\"reason\":\"Check-up\"}";
    }

    private String guest() {
        Map<String, String> values = new LinkedHashMap<>(Map.ofEntries(
                Map.entry("doctorProfileId", String.valueOf(doctorId)), Map.entry("date", day.toString()), Map.entry("time", "09:00"),
                Map.entry("firstName", "Maria"), Map.entry("lastName", "Santos"),
                Map.entry("dateOfBirth", "1990-05-06"), Map.entry("sex", "FEMALE"), Map.entry("phone", "0917 555 0101"),
                Map.entry("email", "maria@test.local"), Map.entry("bloodType", "O+"), Map.entry("visitedBefore", "NOT_SURE")));
        return values.entrySet().stream().map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
                .collect(Collectors.joining(",", "{", "}"));
    }

    @Autowired private org.springframework.jdbc.core.JdbcTemplate jdbc;

    private long jdbcAppointmentId(String appointmentNo) {
        return jdbc.queryForObject("select id from appointments where appointment_no = ?", Long.class, appointmentNo);
    }

    private User createUser(String roleName, Department department) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").department(department).build());
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).isActive(true).build());
    }

    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        var builder = request(method, url).with(csrf())
                .with(actor == null ? r -> r : user(UserPrincipal.fromUser(actor)));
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
