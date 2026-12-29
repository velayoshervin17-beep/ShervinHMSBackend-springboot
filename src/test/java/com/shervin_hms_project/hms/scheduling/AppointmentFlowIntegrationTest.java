package com.shervin_hms_project.hms.scheduling;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Appointment;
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
import java.time.LocalTime;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AppointmentFlowIntegrationTest {

    private static final String EVERY_DAY = "[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"]";
    private static final String GUEST = "\"guestName\":\"Ivan\",\"guestPhone\":\"0917\",\"guestEmail\":\"guest@test.local\"";
    private static final String APPOINTMENTS = "/api/appointments";

    @Autowired private MockMvc mockMvc;
    @Autowired private AppointmentRepository appointmentRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;

    private final LocalDate tomorrow = LocalDate.now().plusDays(1);
    private User admin;
    private User doctor;
    private User frontDesk;
    private User nurse;
    private long doctorId;
    private static final String CANCEL =
            "{\"status\":\"CANCELLED\",\"cancellationReason\":\"PATIENT_REQUEST\",\"cancellationNote\":\"Feels better\"}";

    private String schedules;
    private long scheduleId;
    private String ana;

    @BeforeEach
    void setUp() throws Exception {
        admin = createUser("ADMIN");
        doctor = createUser("DOCTOR");
        frontDesk = createUser("FRONT_DESK");
        nurse = createUser("NURSE");
        doctorId = doctorProfileRepository.save(DoctorProfile.builder().employee(doctor.getEmployee()).build()).getId();
        schedules = "/api/doctors/" + doctorId + "/schedules";
        scheduleId = id(call(admin, HttpMethod.POST, schedules, schedule("08:00", "10:00", true), 201));
        ana = "\"patientId\":" + id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"Ana\",\"lastName\":\"Reyes\",\"dateOfBirth\":\"1990-01-02\",\"sex\":\"FEMALE\",\"phone\":\"0917\"}", 201));
    }

    @Test
    void frontDeskBooksListsAndCancelsAndDoctorsOnlyRead() throws Exception {
        String booked = call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30"), 201);
        assertEquals("CONFIRMED", read(booked, "$.status"));
        assertEquals("Ana Reyes", read(booked, "$.patientName"));
        assertEquals("DOCTOR Tester", read(booked, "$.doctor"));
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30"), 409);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:10"), 400);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(GUEST, tomorrow, "09:00"), 400);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana + "," + GUEST, tomorrow, "09:00"), 400);
        String early = call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201);

        String list = APPOINTMENTS + "?doctorId=" + doctorId + "&date=" + tomorrow;
        assertEquals(List.of("08:00:00", "08:30:00"), read(call(doctor, HttpMethod.GET, list, null, 200), "$.items[*].time"));
        assertEquals(0, (int) read(call(doctor, HttpMethod.GET, list + "&status=PENDING&status=COMPLETED", null, 200), "$.totalItems"));
        assertEquals(0, (int) read(call(doctor, HttpMethod.GET, list.replace(tomorrow.toString(), "2020-01-01"), null, 200), "$.totalItems"));

        String url = APPOINTMENTS + "/" + id(early);
        assertNull(read(call(doctor, HttpMethod.GET, url, null, 200), "$.guestName"));
        call(doctor, HttpMethod.PATCH, url + "/status", CANCEL, 403);
        call(doctor, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "09:00"), 403);
        call(nurse, HttpMethod.GET, APPOINTMENTS, null, 403);
        call(frontDesk, HttpMethod.GET, APPOINTMENTS + "/999999999", null, 404);

        assertEquals(List.of("09:00:00", "09:30:00"), slots(tomorrow));
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CANCELLED"), 400);
        call(frontDesk, HttpMethod.PATCH, url + "/status", CANCEL.replace("PATIENT_REQUEST", "OTHER").replace("Feels better", " "), 400);
        call(frontDesk, HttpMethod.PATCH, url + "/status", CANCEL.replace("CANCELLED", "CONFIRMED"), 400);
        String cancelled = call(frontDesk, HttpMethod.PATCH, url + "/status", CANCEL, 200);
        assertEquals("PATIENT_REQUEST", read(cancelled, "$.cancellationReason"));
        assertEquals("Feels better", read(cancelled, "$.cancellationNote"));
        assertEquals("FRONT_DESK Tester", read(cancelled, "$.cancelledBy"));
        assertNotNull(read(cancelled, "$.cancelledAt"));
        appointmentRepository.flush();
        assertEquals(List.of("08:00:00", "09:00:00", "09:30:00"), slots(tomorrow));
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CONFIRMED"), 409);
    }

    @Test
    void anAppointmentMovesOneStepAtATimeAndOnTheRightDay() throws Exception {
        String url = APPOINTMENTS + "/" + id(call(frontDesk, HttpMethod.POST, APPOINTMENTS,
                booking(ana, tomorrow, "08:00").replace("FRONT_DESK", "ONLINE"), 201));
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CHECKED_IN"), 409);
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CONFIRMED"), 200);
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CHECKED_IN"), 409);
        call(frontDesk, HttpMethod.PATCH, url + "/status", status("NO_SHOW"), 409);
        call(frontDesk, HttpMethod.PATCH, url + "/status", "{}", 400);

        long today = saveAppointment(LocalDate.now(), LocalTime.MIN);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", status("COMPLETED"), 409);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", status("CHECKED_IN"), 200);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", CANCEL, 409);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", status("COMPLETED"), 200);
        appointmentRepository.flush();

        long yesterday = saveAppointment(LocalDate.now().minusDays(1), LocalTime.of(8, 0));
        assertEquals("NO_SHOW", read(call(frontDesk, HttpMethod.PATCH,
                APPOINTMENTS + "/" + yesterday + "/status", status("NO_SHOW"), 200), "$.status"));
        appointmentRepository.flush();
    }

    @Test
    void pastTimesCannotBeBooked() throws Exception {
        LocalDate yesterday = LocalDate.now().minusDays(1);
        assertEquals(List.of(), slots(yesterday));
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, yesterday, "08:00"), 400);
    }

    @Test
    void aScheduleCanBeCorrectedAndMayNotOverlapAnother() throws Exception {
        String url = schedules + "/" + scheduleId;
        call(frontDesk, HttpMethod.PUT, url, schedule("08:00", "09:00", true), 403);
        call(admin, HttpMethod.POST, schedules, schedule("09:30", "12:00", true), 409);
        call(admin, HttpMethod.PUT, url, schedule("09:00", "08:00", true), 400);
        call(admin, HttpMethod.PUT, url, schedule("08:00", "09:00", true), 200);
        assertEquals(List.of("08:00:00", "08:30:00"), slots(tomorrow));
        call(admin, HttpMethod.POST, schedules, schedule("09:30", "12:00", true), 201);
        call(admin, HttpMethod.PUT, url, schedule("08:00", "11:00", true), 409);
        call(admin, HttpMethod.PUT, url, schedule("08:00", "11:00", false), 200);
        assertEquals("09:30:00", slots(tomorrow).getFirst());
        call(admin, HttpMethod.PUT, "/api/doctors/999999999/schedules/" + scheduleId, schedule("08:00", "09:00", true), 404);
    }

    @Test
    void anAppointmentIsMovedWithAReasonAndKeepsItsNumberAndHistory() throws Exception {
        String booked = call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30"), 201);
        String url = APPOINTMENTS + "/" + id(booked);
        String move = move(doctorId, tomorrow.plusDays(1), "09:00");

        call(doctor, HttpMethod.POST, url + "/reschedule", move, 403);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move.replace("\"PATIENT_REQUEST\"", "null"), 400);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move.replace("PATIENT_REQUEST", "OTHER"), 400);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move(doctorId, tomorrow, "08:00"), 400);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move(doctorId, tomorrow, "08:10"), 400);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move(doctorId, LocalDate.now().minusDays(1), "09:00"), 400);
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move(doctorId, tomorrow, "08:30"), 409);
        assertEquals(List.of(), read(call(doctor, HttpMethod.GET, url + "/reschedules", null, 200), "$"));

        String moved = call(frontDesk, HttpMethod.POST, url + "/reschedule", move, 200);
        assertEquals("CONFIRMED", read(moved, "$.status"));
        assertEquals(0, (int) read(booked, "$.rescheduleCount"));
        assertEquals(1, (int) read(moved, "$.rescheduleCount"));
        assertEquals((String) read(booked, "$.appointmentNo"), read(moved, "$.appointmentNo"));
        assertEquals("09:00:00", read(moved, "$.time"));
        assertEquals(List.of("08:00:00", "09:00:00", "09:30:00"), slots(tomorrow));
        assertEquals(List.of("08:00:00", "08:30:00", "09:30:00"), slots(tomorrow.plusDays(1)));
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow.plusDays(1), "09:00"), 409);

        call(frontDesk, HttpMethod.POST, url + "/reschedule",
                move(doctorId, tomorrow, "09:30").replace("PATIENT_REQUEST", "OTHER").replace("\"note\":null", "\"note\":\"Road closed\""), 200);
        String history = call(doctor, HttpMethod.GET, url + "/reschedules", null, 200);
        assertEquals(List.of("OTHER", "PATIENT_REQUEST"), read(history, "$[*].reason"));
        assertEquals("Road closed", read(history, "$[0].note"));
        assertEquals("08:00:00", read(history, "$[1].previousTime"));
        assertEquals(tomorrow.toString(), read(history, "$[1].previousDate"));
        assertEquals("09:00:00", read(history, "$[1].newTime"));
        assertEquals("FRONT_DESK Tester", read(history, "$[1].rescheduledBy"));
        call(nurse, HttpMethod.GET, url + "/reschedules", null, 403);
        call(frontDesk, HttpMethod.GET, APPOINTMENTS + "/999999999/reschedules", null, 404);

        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CONFIRMED"), 409);
        call(frontDesk, HttpMethod.PATCH, url + "/status", CANCEL, 200);
        appointmentRepository.flush();
        call(frontDesk, HttpMethod.POST, url + "/reschedule", move, 409);
    }

    @Test
    void anAppointmentMovedBeforeMovesConfirmedItCanStillBeConfirmed() throws Exception {
        long id = saveAppointment(tomorrow, LocalTime.of(8, 0));
        Appointment appointment = appointmentRepository.findById(id).orElseThrow();
        appointment.setStatus(AppointmentStatus.RESCHEDULED);
        appointmentRepository.saveAndFlush(appointment);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + id + "/status", status("CONFIRMED"), 200);
    }

    @Test
    void anAppointmentThatHasStartedOrEndedCannotBeMoved() throws Exception {
        long id = saveAppointment(LocalDate.now(), LocalTime.MIN);
        for (AppointmentStatus closed : List.of(AppointmentStatus.CHECKED_IN, AppointmentStatus.COMPLETED,
                AppointmentStatus.CANCELLED)) {
            Appointment appointment = appointmentRepository.findById(id).orElseThrow();
            appointment.setStatus(closed);
            appointmentRepository.saveAndFlush(appointment);
            call(frontDesk, HttpMethod.POST, APPOINTMENTS + "/" + id + "/reschedule", move(doctorId, tomorrow, "08:00"), 409);
        }
    }

    @Test
    void anAppointmentMovesOnlyToADoctorOfTheSameDepartment() throws Exception {
        User other = createUser("DOCTOR");
        long otherId = doctorProfileRepository.save(DoctorProfile.builder().employee(other.getEmployee()).build()).getId();
        call(admin, HttpMethod.POST, "/api/doctors/" + otherId + "/schedules", schedule("08:00", "10:00", true), 201);
        String url = APPOINTMENTS + "/" + id(call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201));

        call(frontDesk, HttpMethod.POST, url + "/reschedule", move(otherId, tomorrow, "08:00"), 400);
        var department = departmentRepository.findByCode("MED").orElseThrow();
        doctor.getEmployee().setDepartment(department);
        other.getEmployee().setDepartment(department);
        employeeRepository.flush();
        String moved = call(frontDesk, HttpMethod.POST, url + "/reschedule", move(otherId, tomorrow, "08:00"), 200);
        assertEquals((int) otherId, (int) read(moved, "$.doctorProfileId"));
        assertEquals(0, (int) read(call(frontDesk, HttpMethod.GET, APPOINTMENTS + "?doctorId=" + doctorId, null, 200), "$.totalItems"));
        assertEquals(1, (int) read(call(frontDesk, HttpMethod.GET, APPOINTMENTS + "?doctorId=" + otherId, null, 200), "$.totalItems"));
        assertEquals("08:00:00", slots(tomorrow).getFirst());
    }

    @Test
    void aShorterSlotLengthDoesNotDoubleBookALongerAppointment() throws Exception {
        String url = schedules + "/" + scheduleId;
        String hour = schedule("08:00", "10:00", true).replace("\"slotMinutes\":30", "\"slotMinutes\":60");
        call(admin, HttpMethod.PUT, url, hour, 200);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201);
        String late = call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow.plusDays(1), "09:00"), 201);

        call(admin, HttpMethod.PUT, url, schedule("08:00", "10:00", true), 200);
        assertEquals(List.of("09:00:00", "09:30:00"), slots(tomorrow));
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30"), 409);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS + "/" + id(late) + "/reschedule", move(doctorId, tomorrow, "08:30"), 409);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS + "/" + id(late) + "/reschedule", move(doctorId, tomorrow, "09:00"), 200);
        assertEquals(List.of("09:30:00"), slots(tomorrow));
    }

    @Test
    void appointmentsAreFoundCountedAndTheirHistoryIsKept() throws Exception {
        String url = APPOINTMENTS + "/" + id(call(frontDesk, HttpMethod.POST, APPOINTMENTS,
                booking(ana, tomorrow, "08:00").replace("FRONT_DESK", "ONLINE"), 201));
        long guest = id(call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow.plusDays(1), "08:30"), 201));
        Appointment asGuest = appointmentRepository.findById(guest).orElseThrow();
        asGuest.setPatient(null);
        asGuest.setGuestFirstName("Ivan");
        asGuest.setGuestLastName("Zafranco");
        asGuest.setGuestPhone("09170001234");
        asGuest.setGuestEmail("guest@test.local");
        appointmentRepository.saveAndFlush(asGuest);
        String no = read(call(doctor, HttpMethod.GET, url, null, 200), "$.appointmentNo");

        String mine = "?doctorId=" + doctorId;
        assertEquals(1, found(mine + "&q=" + no.toLowerCase()));
        assertEquals(1, found(mine + "&q=reyes ana"));
        assertEquals(1, found(mine + "&q=ivan zaf"));
        assertEquals(1, found(mine + "&q=0001234"));
        assertEquals(0, found(mine + "&q=nobody"));
        assertEquals(1, found(mine + "&unlinked=true"));
        assertEquals(1, found(mine + "&source=ONLINE"));
        assertEquals(0, found(mine + "&department=No such department"));
        assertEquals(2, found(mine + "&from=" + tomorrow + "&to=" + tomorrow.plusDays(1)));
        assertEquals(1, found(mine + "&to=" + tomorrow));
        String dates = "$.items[*].date";
        assertEquals(List.of(tomorrow.toString(), tomorrow.plusDays(1).toString()),
                read(call(doctor, HttpMethod.GET, APPOINTMENTS + mine + "&ascending=true", null, 200), dates));
        assertEquals(List.of(tomorrow.plusDays(1).toString(), tomorrow.toString()),
                read(call(doctor, HttpMethod.GET, APPOINTMENTS + mine, null, 200), dates));

        call(frontDesk, HttpMethod.PATCH, url + "/status", status("CONFIRMED"), 200);
        String counts = APPOINTMENTS + "/counts" + mine + "&from=" + tomorrow + "&to=";
        String counted = call(doctor, HttpMethod.GET, counts + tomorrow, null, 200);
        assertEquals(List.of("CONFIRMED"), read(counted, "$[*].status"));
        assertEquals(List.of(1), read(counted, "$[*].count"));
        call(doctor, HttpMethod.GET, counts + tomorrow.plusYears(1), null, 400);
        call(nurse, HttpMethod.GET, counts + tomorrow, null, 403);

        String history = call(doctor, HttpMethod.GET, url + "/history", null, 200);
        assertEquals(List.of("CONFIRMED", "BOOKED"), read(history, "$[*].event"));
        assertEquals(List.of("FRONT_DESK Tester", "FRONT_DESK Tester"), read(history, "$[*].by"));
        call(nurse, HttpMethod.GET, url + "/history", null, 403);
        call(doctor, HttpMethod.GET, APPOINTMENTS + "/999999999/history", null, 404);
    }

    @Test
    void aDoctorCompletesOnlyTheirOwnCheckedInVisits() throws Exception {
        long today = saveAppointment(LocalDate.now(), LocalTime.MIN);
        String complete = APPOINTMENTS + "/" + today + "/complete";
        call(doctor, HttpMethod.POST, complete, null, 409);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", status("CHECKED_IN"), 200);
        call(createUser("DOCTOR"), HttpMethod.POST, complete, null, 403);
        call(frontDesk, HttpMethod.POST, complete, null, 403);
        call(nurse, HttpMethod.POST, complete, null, 403);
        assertEquals("COMPLETED", read(call(doctor, HttpMethod.POST, complete, null, 200), "$.status"));
        assertEquals("DOCTOR Tester", read(call(doctor, HttpMethod.GET, APPOINTMENTS + "/" + today + "/history", null, 200), "$[0].by"));
        call(doctor, HttpMethod.POST, complete, null, 409);
    }

    @Test
    void aNoShowGetsANewTimeWithTheSameNumber() throws Exception {
        long missed = saveAppointment(LocalDate.now().minusDays(1), LocalTime.of(8, 0));
        String url = APPOINTMENTS + "/" + missed;
        String before = call(frontDesk, HttpMethod.PATCH, url + "/status", status("NO_SHOW"), 200);
        String after = call(frontDesk, HttpMethod.POST, url + "/reschedule", move(doctorId, tomorrow, "08:00"), 200);
        assertEquals("CONFIRMED", read(after, "$.status"));
        assertEquals((String) read(before, "$.appointmentNo"), read(after, "$.appointmentNo"));
        assertEquals(1, (int) read(after, "$.rescheduleCount"));
    }

    @Test
    void staffCorrectAnAppointmentUntilCheckIn() throws Exception {
        String url = APPOINTMENTS + "/" + id(call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201));
        String edit = "{\"type\":\"FOLLOW_UP\",\"reason\":\" Results \",\"additionalNotes\":\"Brings an X-ray\"}";
        call(doctor, HttpMethod.PUT, url, edit, 403);
        call(frontDesk, HttpMethod.PUT, url, edit.replace("Results", ""), 400);
        call(frontDesk, HttpMethod.PUT, url, edit.replace("Results", "x".repeat(1001)), 400);
        String edited = call(frontDesk, HttpMethod.PUT, url, edit, 200);
        assertEquals("FOLLOW_UP", read(edited, "$.type"));
        assertEquals("Results", read(edited, "$.reason"));
        assertEquals("Brings an X-ray", read(edited, "$.additionalNotes"));
        call(frontDesk, HttpMethod.PUT, url, edit, 200);
        assertEquals(List.of("EDITED", "BOOKED"), read(call(frontDesk, HttpMethod.GET, url + "/history", null, 200), "$[*].event"));

        long today = saveAppointment(LocalDate.now(), LocalTime.MIN);
        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + today + "/status", status("CHECKED_IN"), 200);
        call(frontDesk, HttpMethod.PUT, APPOINTMENTS + "/" + today, edit, 409);
        call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30").replace("Check-up", " "), 400);
    }

    @Test
    void staffSeeOtherAppointmentsOfTheSamePersonThatDay() throws Exception {
        String first = call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:00"), 201);
        long second = id(call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "08:30"), 201));
        String sameDay = APPOINTMENTS + "/same-day?date=" + tomorrow;
        String ofPatient = sameDay + "&patientId=" + read(first, "$.patientId");
        String ofSecond = sameDay + "&appointmentId=" + second;
        assertEquals(List.of("08:00:00", "08:30:00"), read(call(frontDesk, HttpMethod.GET, ofPatient, null, 200), "$[*].time"));
        assertEquals(List.of("08:00:00"), read(call(frontDesk, HttpMethod.GET, ofSecond, null, 200), "$[*].time"));

        // The same person booked online as a guest: the name and birth date tell.
        Appointment guest = appointmentRepository.findById(second).orElseThrow();
        guest.setGuestFirstName(guest.getPatient().getFirstName().toUpperCase());
        guest.setGuestLastName(guest.getPatient().getLastName());
        guest.setGuestBirthDate(guest.getPatient().getDateOfBirth());
        guest.setGuestPhone("0917");
        guest.setGuestEmail("guest@test.local");
        guest.setPatient(null);
        appointmentRepository.saveAndFlush(guest);
        assertEquals(2, ((List<?>) read(call(frontDesk, HttpMethod.GET, ofPatient, null, 200), "$")).size());
        assertEquals(List.of("08:00:00"), read(call(frontDesk, HttpMethod.GET, ofSecond, null, 200), "$[*].time"));

        call(frontDesk, HttpMethod.PATCH, APPOINTMENTS + "/" + id(first) + "/status", CANCEL, 200);
        appointmentRepository.flush();
        assertEquals(0, ((List<?>) read(call(frontDesk, HttpMethod.GET, ofSecond, null, 200), "$")).size());
        call(frontDesk, HttpMethod.GET, sameDay, null, 400);
        call(doctor, HttpMethod.GET, ofPatient, null, 403);
    }

    private int found(String query) throws Exception {
        return read(call(doctor, HttpMethod.GET, APPOINTMENTS + query, null, 200), "$.totalItems");
    }

    private String move(long toDoctor, LocalDate date, String time) {
        return "{\"doctorProfileId\":%d,\"date\":\"%s\",\"time\":\"%s\",\"reason\":\"PATIENT_REQUEST\",\"note\":null}"
                .formatted(toDoctor, date, time);
    }

    private List<String> slots(LocalDate date) throws Exception {
        return read(call(frontDesk, HttpMethod.GET, "/api/doctors/" + doctorId + "/slots?date=" + date, null, 200), "$[*].time");
    }

    private String schedule(String start, String end, boolean active) {
        return "{\"days\":%s,\"startTime\":\"%s\",\"endTime\":\"%s\",\"slotMinutes\":30,\"active\":%s}"
                .formatted(EVERY_DAY, start, end, active);
    }

    private String booking(String who, LocalDate date, String time) {
        return "{%s,\"doctorProfileId\":%d,\"date\":\"%s\",\"time\":\"%s\",\"type\":\"CONSULTATION\",\"source\":\"FRONT_DESK\",\"reason\":\"Check-up\"}"
                .formatted(who, doctorId, date, time);
    }

    private String status(String status) {
        return "{\"status\":\"" + status + "\"}";
    }

    /** Copies a booked appointment to a date the endpoint does not accept. */
    private long saveAppointment(LocalDate date, LocalTime time) throws Exception {
        long id = id(call(frontDesk, HttpMethod.POST, APPOINTMENTS, booking(ana, tomorrow, "09:30"), 201));
        Appointment appointment = appointmentRepository.findById(id).orElseThrow();
        appointment.setDate(date);
        appointment.setTime(time);
        appointment.setStatus(AppointmentStatus.CONFIRMED);
        return appointmentRepository.saveAndFlush(appointment).getId();
    }

    private User createUser(String roleName) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").build());
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).isActive(true).build());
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
