package com.shervin_hms_project.hms.scheduling;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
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
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.test.context.transaction.TestTransaction;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.time.YearMonth;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicInteger;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Guests book without signing in, and staff connect a booking to a patient record. */
@SpringBootTest(properties = "app.rate-limit.booking-per-minute=3")
@AutoConfigureMockMvc
@Transactional
class GuestBookingIntegrationTest {

    private static final String BOOKING = "/api/public/booking";
    private static final String BOOK = BOOKING + "/appointments";
    /** Every booking uses its own address, because attempts are counted per address. */
    private static final AtomicInteger ADDRESS = new AtomicInteger();

    @Autowired private MockMvc mockMvc;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private PatientRepository patientRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    private final LocalDate tomorrow = LocalDate.now().plusDays(1);
    private Department department;
    private User admin;
    private User frontDesk;
    private User doctor;
    private long doctorId;
    private String departmentUrl;

    @BeforeEach
    void setUp() throws Exception {
        department = departmentRepository.save(Department.builder().code("T" + (System.nanoTime() % 100_000_000)).name("Test department").build());
        departmentUrl = BOOKING + "/departments/" + department.getId();
        admin = createUser("ADMIN", null);
        frontDesk = createUser("FRONT_DESK", null);
        doctor = createUser("DOCTOR", department);
        doctorId = createDoctor(doctor, "08:00", "09:00");
    }

    @Test
    void aGuestBooksWithoutSigningInAndWithoutAPatientRecord() throws Exception {
        long patients = patientRepository.count();
        String departments = call(null, HttpMethod.GET, BOOKING + "/departments", null, 200);
        assertEquals(List.of(1), read(departments, "$[?(@.id == " + department.getId() + ")].doctors"));
        String doctors = call(null, HttpMethod.GET, departmentUrl + "/doctors", null, 200);
        assertEquals("DOCTOR Tester", read(doctors, "$[0].name"));
        assertEquals("Cardiology", read(doctors, "$[0].specialty"));
        assertEquals(List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN"), read(doctors, "$[0].days"));
        assertEquals(List.of("08:00:00", "08:30:00"), slots(tomorrow));

        String booked = call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201);
        assertTrue(this.<String>read(booked, "$.appointmentNo").startsWith("APT-"));
        assertEquals("PENDING", read(booked, "$.status"));
        assertEquals("DOCTOR Tester", read(booked, "$.doctor"));
        assertEquals("Test department", read(booked, "$.department"));
        assertEquals(List.of("08:30:00"), slots(tomorrow));
        assertEquals(patients, patientRepository.count());

        String seen = appointment(booked);
        assertEquals("ONLINE", read(seen, "$.source"));
        assertEquals("Maria S. Pe\u00f1a", read(seen, "$.guestName"));
        assertEquals("1990-05-06", read(seen, "$.guestBirthDate"));
        assertEquals("NOT_SURE", read(seen, "$.guestVisitedBefore"));
        assertEquals("O+", read(seen, "$.guestBloodType"));
        assertNull(read(seen, "$.patientId"));
    }

    @Test
    void aTakenPastOrUnknownTimeIsRefused() throws Exception {
        call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201);
        call(null, HttpMethod.POST, BOOK, guest(Map.of()), 409);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("time", "08:10")), 409);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("date", LocalDate.now().minusDays(1).toString())), 409);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("date", LocalDate.now().plusDays(200).toString())), 409);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("doctorProfileId", "999999999")), 400);
        assertEquals(List.of(), slots(LocalDate.now().minusDays(1)));
    }

    @Test
    void requiredDetailsAreChecked() throws Exception {
        for (String field : List.of("firstName", "lastName", "dateOfBirth", "sex", "phone", "email", "visitedBefore", "date", "time", "doctorProfileId")) {
            String answer = call(null, HttpMethod.POST, BOOK, guest(Map.of(field, "")), 400);
            if (!List.of("sex", "visitedBefore").contains(field)) {
                assertTrue(answer.contains("\"field\":\"" + field + "\""), field + ": " + answer);
            }
        }
        call(null, HttpMethod.POST, BOOK, guest(Map.of("email", "not-an-email")), 400);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("phone", "call me")), 400);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("bloodType", "Z+")), 400);
        call(null, HttpMethod.GET, departmentUrl + "/slots", null, 400);
        assertEquals(List.of("08:00:00", "08:30:00"), slots(tomorrow));
    }

    @Test
    void bookingHasItsOwnLimitPerAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            assertEquals(400, bookFrom("10.9.9.9"));
        }
        assertEquals(429, bookFrom("10.9.9.9"));
        assertEquals(400, bookFrom("10.9.9.8"));
    }

    @Test
    void anyDoctorGivesEachTimeToTheLeastBusyFreeDoctor() throws Exception {
        long second = createDoctor(createUser("DOCTOR", department), "08:30", "09:30");
        String url = departmentUrl + "/slots?date=" + tomorrow;
        assertEquals(List.of("08:00:00", "08:30:00", "09:00:00"), read(call(null, HttpMethod.GET, url, null, 200), "$[*].time"));

        call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201);
        String slots = call(null, HttpMethod.GET, url, null, 200);
        assertEquals(List.of("08:30:00", "09:00:00"), read(slots, "$[*].time"));
        assertEquals((int) second, (int) read(slots, "$[0].doctorProfileId"));
        assertEquals(List.of("08:30:00"), slots(tomorrow));
    }

    @Test
    void daysShowClinicsAndFullDays() throws Exception {
        String url = departmentUrl + "/days?doctorId=" + doctorId + "&month=" + YearMonth.from(tomorrow);
        String day = "$.days[?(@.date == '" + tomorrow + "')].open";
        assertEquals(List.of(true), read(call(null, HttpMethod.GET, url, null, 200), day));
        call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201);
        call(null, HttpMethod.POST, BOOK, guest(Map.of("time", "08:30")), 201);
        String days = call(null, HttpMethod.GET, url, null, 200);
        assertEquals(List.of(false), read(days, day));
        assertEquals(LocalDate.now().plusDays(90).toString(), read(days, "$.lastDate"));
        String past = departmentUrl + "/days?month=" + YearMonth.now().minusMonths(1);
        assertEquals(List.of(), read(call(null, HttpMethod.GET, past, null, 200), "$.days"));
    }

    @Test
    void theFrontDeskAndTheDoctorAreTold() throws Exception {
        String booked = call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201);
        TestTransaction.flagForCommit();
        TestTransaction.end();
        try {
            for (User told : List.of(frontDesk, doctor)) {
                assertEquals(1, jdbc.queryForObject("select count(*) from notification_recipients r join notifications n on n.id = r.notification_id "
                        + "where r.user_id = ? and n.type = 'APPOINTMENT_BOOKED' and n.message like ?", Integer.class,
                        told.getId(), "%" + read(booked, "$.appointmentNo") + "%"));
            }
        } finally {
            jdbc.update("delete from appointments where doctor_profile_id = ?", doctorId);
            jdbc.update("delete from physician_schedules where doctor_profile_id = ?", doctorId);
            jdbc.update("delete from doctor_profiles where id = ?", doctorId);
            for (User user : List.of(admin, frontDesk, doctor)) {
                jdbc.update("delete from notifications where id in (select notification_id from notification_recipients where user_id = ?)", user.getId());
                jdbc.update("delete from users where id = ?", user.getId());
                jdbc.update("delete from employees where id = ?", user.getEmployee().getId());
            }
            jdbc.update("delete from departments where id = ?", department.getId());
        }
    }

    @Test
    void onlyRecordsWithTwoMatchingDetailsAreSuggested() throws Exception {
        long same = patient("MARIA", "Pena", "1990-05-06", "+63 917-555-0101", null);
        long namePhone = patient(" maria", "PE\u00d1A ", "1971-01-01", "0917 555 0101", "A+");
        long birthDateOnly = patient("Other", "Person", "1990-05-06", "0999", null);
        long id = id(appointment(call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201)));

        String url = "/api/appointments/" + id + "/patient-matches";
        String matches = call(frontDesk, HttpMethod.GET, url, null, 200);
        List<Integer> found = read(matches, "$[*].patientId");
        assertEquals((int) same, found.getFirst());
        assertTrue(found.contains((int) namePhone));
        assertFalse(found.contains((int) birthDateOnly));
        assertEquals(Map.of("PATIENT_ID", "NOT_COMPARED", "FULL_NAME", "MATCHED", "BIRTH_DATE", "MATCHED",
                "PHONE", "MATCHED", "BLOOD_TYPE", "NOT_COMPARED"), read(matches, "$[0].fields"));
        assertEquals(9, (int) read(matches, "$[0].score"));
        assertEquals(List.of("DIFFERENT"), read(matches, "$[?(@.patientId == " + namePhone + ")].fields.BLOOD_TYPE"));
        call(createUser("NURSE", null), HttpMethod.GET, url, null, 403);
    }

    @Test
    void aGivenPatientIdIsCheckedFirst() throws Exception {
        patient("Maria", "Pe\u00f1a", "1990-05-06", "0917 555 0101", "O+");
        long given = patient("Someone", "Else", "1950-01-01", "0999", null);
        String patientNo = patientRepository.findById(given).orElseThrow().getPatientNo();
        long id = id(appointment(call(null, HttpMethod.POST, BOOK, guest(Map.of("patientIdProvided", " " + patientNo.toLowerCase())), 201)));
        String matches = call(frontDesk, HttpMethod.GET, "/api/appointments/" + id + "/patient-matches", null, 200);
        assertEquals((int) given, (int) read(matches, "$[0].patientId"));
        assertEquals("MATCHED", read(matches, "$[0].fields.PATIENT_ID"));
        assertEquals("DIFFERENT", read(matches, "$[1].fields.PATIENT_ID"));
    }

    @Test
    void staffLinkABookingOnce() throws Exception {
        long patient = patient("Maria", "Pe\u00f1a", "1990-05-06", "0917 555 0101", "O+");
        String url = "/api/appointments/" + id(appointment(call(null, HttpMethod.POST, BOOK, guest(Map.of()), 201)));
        String link = "{\"patientId\":" + patient + "}";
        call(doctor, HttpMethod.POST, url + "/link-patient", link, 403);
        call(frontDesk, HttpMethod.POST, url + "/link-patient", "{\"patientId\":999999999}", 400);
        String linked = call(frontDesk, HttpMethod.POST, url + "/link-patient", link, 200);
        patientRepository.flush();
        assertEquals((int) patient, (int) read(linked, "$.patientId"));
        assertEquals("Maria", read(linked, "$.guestFirstName"));
        assertEquals(1, jdbc.queryForObject("select count(*) from audit_logs where action = 'LINK_PATIENT' and entity_id = ?",
                Integer.class, id(linked)));
        call(frontDesk, HttpMethod.POST, url + "/link-patient", link, 409);
        call(frontDesk, HttpMethod.GET, url + "/patient-matches", null, 409);
        assertEquals(1, (int) read(call(frontDesk, HttpMethod.GET, "/api/appointments?patientId=" + patient, null, 200), "$.totalItems"));
    }

    private List<String> slots(LocalDate date) throws Exception {
        return read(call(null, HttpMethod.GET, departmentUrl + "/slots?doctorId=" + doctorId + "&date=" + date, null, 200), "$[*].time");
    }

    /** A complete booking for tomorrow at 8:00. changes replaces values; an empty value is sent as "". */
    private String guest(Map<String, String> changes) {
        Map<String, String> values = new java.util.LinkedHashMap<>(Map.ofEntries(
                Map.entry("doctorProfileId", String.valueOf(doctorId)), Map.entry("date", tomorrow.toString()), Map.entry("time", "08:00"),
                Map.entry("firstName", "Maria"), Map.entry("middleName", "Santos"), Map.entry("lastName", "Pe\u00f1a"),
                Map.entry("dateOfBirth", "1990-05-06"), Map.entry("sex", "FEMALE"), Map.entry("phone", "0917 555 0101"),
                Map.entry("email", "maria@test.local"), Map.entry("bloodType", "O+"), Map.entry("visitedBefore", "NOT_SURE")));
        values.putAll(changes);
        return values.entrySet().stream().map(e -> "\"" + e.getKey() + "\":\"" + e.getValue() + "\"")
                .collect(java.util.stream.Collectors.joining(",", "{", "}"));
    }

    private int bookFrom(String address) throws Exception {
        return mockMvc.perform(request(HttpMethod.POST, BOOK).with(csrf()).with(r -> { r.setRemoteAddr(address); return r; })
                .contentType(MediaType.APPLICATION_JSON).content("{}")).andReturn().getResponse().getStatus();
    }

    private long patient(String firstName, String lastName, String dateOfBirth, String phone, String bloodType) throws Exception {
        long id = id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"%s\",\"lastName\":\"%s\",\"dateOfBirth\":\"%s\",\"sex\":\"FEMALE\",\"phone\":\"%s\",\"bloodType\":%s}"
                        .formatted(firstName, lastName, dateOfBirth, phone, bloodType == null ? null : "\"" + bloodType + "\""), 201));
        patientRepository.flush();
        return id;
    }

    /** The booked appointment as staff see it. */
    private String appointment(String booked) throws Exception {
        long id = jdbc.queryForObject("select id from appointments where appointment_no = ?", Long.class, this.<String>read(booked, "$.appointmentNo"));
        return call(frontDesk, HttpMethod.GET, "/api/appointments/" + id, null, 200);
    }

    private long createDoctor(User account, String start, String end) throws Exception {
        long id = doctorProfileRepository.save(DoctorProfile.builder().employee(account.getEmployee()).specialty("Cardiology").build()).getId();
        call(admin, HttpMethod.POST, "/api/doctors/" + id + "/schedules",
                "{\"days\":[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"],\"startTime\":\"%s\",\"endTime\":\"%s\",\"slotMinutes\":30}"
                        .formatted(start, end), 201);
        return id;
    }

    private User createUser(String roleName, Department place) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").department(place).build());
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).isActive(true).build());
    }

    /** Without an actor the call comes from a guest. */
    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        String address = "10.8." + ADDRESS.incrementAndGet() / 250 + "." + ADDRESS.get() % 250;
        var builder = request(method, url).with(csrf()).with(r -> { r.setRemoteAddr(address); return r; });
        if (actor != null) {
            builder.with(user(UserPrincipal.fromUser(actor)));
        }
        if (body != null) {
            builder.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(builder).andReturn().getResponse();
        String answer = response.getContentAsString(java.nio.charset.StandardCharsets.UTF_8);
        assertEquals(expectedStatus, response.getStatus(), method + " " + url + ": " + answer);
        return answer;
    }

    private long id(String json) {
        return ((Number) read(json, "$.id")).longValue();
    }

    private <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
