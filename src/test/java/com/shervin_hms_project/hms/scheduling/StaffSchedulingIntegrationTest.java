package com.shervin_hms_project.hms.scheduling;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.Room;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.entity.Ward;
import com.shervin_hms_project.hms.repository.BedRepository;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.RoomRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.entity.*;
import com.shervin_hms_project.hms.repository.*;
import com.shervin_hms_project.hms.security.UserPrincipal;
import com.shervin_hms_project.hms.util.NursingSchedule;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.temporal.TemporalAdjusters;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Weekly nurse schedules, assignments that follow them, and leave of nurses and doctors. Every test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class StaffSchedulingIntegrationTest {

    private static final String WEEKDAY_MORNINGS = "{\"MON\":\"AM\",\"TUE\":\"AM\",\"WED\":\"AM\",\"THU\":\"AM\",\"FRI\":\"AM\"}";

    @Autowired private MockMvc mockMvc;
    @Autowired private EntityManager entityManager;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private NurseProfileRepository nurseProfileRepository;
    @Autowired private BedRepository bedRepository;
    @Autowired private WardRepository wardRepository;
    @Autowired private RoomRepository roomRepository;

    /** A Monday that has not come yet. */
    private final LocalDate monday = LocalDate.now().with(TemporalAdjusters.next(DayOfWeek.MONDAY));
    private final LocalDate saturday = monday.plusDays(5);

    private User admin;
    private User supervisor;
    private User frontDesk;
    private User admissionStaff;
    private User doctor;
    private User nina;
    private User marco;
    private long doctorId;
    private long ninaId;
    private long marcoId;
    private long wardId;
    private Room room;

    @BeforeEach
    void createStaff() {
        admin = createUser("ADMIN", "Alma");
        supervisor = createUser("SUPERVISOR", "Sofia");
        frontDesk = createUser("FRONT_DESK", "Felix");
        admissionStaff = createUser("ADMISSION", "Ada");
        doctor = createUser("DOCTOR", "Diego");
        nina = createUser("NURSE", "Nina");
        marco = createUser("NURSE", "Marco");
        doctorId = doctorProfileRepository.save(DoctorProfile.builder().employee(doctor.getEmployee()).build()).getId();
        ninaId = nurseProfileRepository.save(NurseProfile.builder().employee(nina.getEmployee()).build()).getId();
        marcoId = nurseProfileRepository.save(NurseProfile.builder().employee(marco.getEmployee()).build()).getId();
        Ward ward = wardRepository.save(Ward.builder().name("Test ward " + UUID.randomUUID()).build());
        wardId = ward.getId();
        room = roomRepository.save(Room.builder().ward(ward).number("1").build());
    }

    // Weekly schedule

    @Test
    void aWeeklyScheduleRepeatsUntilItIsReplaced() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        assertEquals("AM", shiftOn(ninaId, monday));
        assertEquals("AM", shiftOn(ninaId, monday.plusWeeks(6)));
        assertNull(shiftOn(ninaId, saturday));

        schedule(ninaId, monday.plusWeeks(1), "{\"MON\":\"NT\"}");
        assertEquals("AM", shiftOn(ninaId, monday));
        assertEquals("NT", shiftOn(ninaId, monday.plusWeeks(1)));
        assertNull(shiftOn(ninaId, monday.plusWeeks(1).plusDays(1)));

        schedule(ninaId, LocalDate.now(), "{\"MON\":\"PM\"}");
        assertEquals("PM", shiftOn(ninaId, monday));
        assertEquals("PM", shiftOn(ninaId, monday.plusWeeks(1)));
    }

    @Test
    void aScheduleNeedsAWorkingDayAndCannotChangeThePast() throws Exception {
        String url = "/api/nurses/" + ninaId + "/schedules";
        call(supervisor, HttpMethod.POST, url, scheduleBody(LocalDate.now().minusDays(1), WEEKDAY_MORNINGS), 400);
        call(supervisor, HttpMethod.POST, url, scheduleBody(monday, "{}"), 400);
        call(supervisor, HttpMethod.POST, url, scheduleBody(monday, "{\"MON\":\"LUNCH\"}"), 400);
        call(supervisor, HttpMethod.POST, url, scheduleBody(monday, "{\"FUNDAY\":\"AM\"}"), 400);
        call(nina, HttpMethod.POST, url, scheduleBody(monday, WEEKDAY_MORNINGS), 403);
        call(frontDesk, HttpMethod.GET, "/api/nurse-schedules?from=" + monday, null, 403);
    }

    @Test
    void oneDayCanDifferFromTheWeeklySchedule() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        String day = "/api/nurses/" + ninaId + "/days/" + saturday;
        call(supervisor, HttpMethod.PUT, day, "{\"shift\":\"PM\",\"wardId\":%d}".formatted(wardId), 200);
        assertEquals("PM", shiftOn(ninaId, saturday));
        assertNull(shiftOn(ninaId, saturday.plusWeeks(1)));

        call(supervisor, HttpMethod.PUT, "/api/nurses/" + ninaId + "/days/" + monday, "{}", 200);
        assertNull(shiftOn(ninaId, monday));
        call(supervisor, HttpMethod.DELETE, "/api/nurses/" + ninaId + "/days/" + monday, null, 200);
        assertEquals("AM", shiftOn(ninaId, monday));

        call(supervisor, HttpMethod.PUT, "/api/nurses/" + ninaId + "/days/" + LocalDate.now().minusDays(2), "{}", 400);
        call(supervisor, HttpMethod.PUT, day, "{\"shift\":\"PM\"}", 400);
    }

    // Assignments

    @Test
    void anAssignmentCountsOnlyOnTheDaysTheNurseWorks() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        long admission = admit();
        assign(admission, ninaId, "AM", 201);

        assertEquals(List.of("Nina Tester"), onDuty(admission, monday, "AM"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday.plusWeeks(5), "AM"));
        assertEquals(List.of(), onDuty(admission, saturday, "AM"));
        assertEquals(List.of(), onDuty(admission, monday, "PM"));
        assertEquals(List.of(saturday.toString(), saturday.plusDays(1).toString()),
                read(board(monday, "AM"), "$.patients[0].daysWithoutNurse"));
        assertEquals(List.of("MON", "TUE", "WED", "THU", "FRI"), read(board(monday, "AM"), "$.patients[0].assignments[0].days"));
    }

    @Test
    void aNurseWithoutAScheduleStillHasThePatientEveryDay() throws Exception {
        long admission = admit();
        assign(admission, ninaId, "AM", 201);
        assertEquals(List.of("Nina Tester"), onDuty(admission, saturday, "AM"));
        assertEquals(List.of(), onDuty(admission, saturday, "PM"));
    }

    @Test
    void anAssignmentCanStartLater() throws Exception {
        long admission = admit();
        call(supervisor, HttpMethod.POST, "/api/admissions/" + admission + "/nurses",
                "{\"nurseProfileId\":%d,\"shift\":\"AM\",\"startsOn\":\"%s\"}".formatted(ninaId, monday.plusDays(1)), 201);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday.plusDays(1), "AM"));
    }

    @Test
    void aNurseCanHaveTwoShiftsOfAPatientButNotTheSameOneTwice() throws Exception {
        long admission = admit();
        assign(admission, ninaId, "AM", 201);
        assign(admission, ninaId, "PM", 201);
        assign(admission, ninaId, "AM", 409);
        call(supervisor, HttpMethod.POST, "/api/admissions/" + admission + "/nurses", "{\"nurseProfileId\":%d}".formatted(ninaId), 409);
    }

    @Test
    void aNurseIsNotAssignedToAShiftTheyNeverWorkOrWhileTheyAreAway() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        long admission = admit();
        assign(admission, ninaId, "NT", 409);
        nurseAbsence(marcoId, LocalDate.now(), monday, 201);
        assign(admission, marcoId, "AM", 409);
    }

    @Test
    void theSupervisorSeesWhatANurseAlreadyHasBeforeAssigning() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        nurseAbsence(marcoId, monday, monday, 201);
        long hers = admit();
        long other = admit();
        assign(hers, ninaId, "AM", 201);
        task(hers, "Check IV line", monday.atTime(8, 0), "Every 4 hours");
        task(other, "Weigh the patient", monday.atTime(9, 0), "Once");

        String seen = call(supervisor, HttpMethod.GET, "/api/nurse-assignments/candidates?admissionId=%d&date=%s&shift=AM"
                .formatted(other, monday), null, 200);
        String ninas = "$.nurses[?(@.nurseProfileId == " + ninaId + ")]";
        assertEquals(List.of("WORKING"), read(seen, ninas + ".status"));
        assertEquals(List.of(1), read(seen, ninas + ".patients.length()"));
        assertEquals(List.of("Check IV line", "Check IV line"), read(seen, ninas + ".tasks[*].task"));
        assertEquals(List.of("AWAY"), read(seen, "$.nurses[?(@.nurseProfileId == " + marcoId + ")].status"));
        assertEquals(1, (int) read(seen, "$.patientTasks.length()"));

        String evening = call(supervisor, HttpMethod.GET, "/api/nurse-assignments/candidates?date=%s&shift=PM".formatted(monday), null, 200);
        assertEquals(List.of("NOT_WORKING"), read(evening, ninas + ".status"));
        call(nina, HttpMethod.GET, "/api/nurse-assignments/candidates?date=%s&shift=PM".formatted(monday), null, 403);
    }

    // Leave and cover of nurses

    @Test
    void aCoverStandsInUntilTheNurseIsBack() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        long absence = nurseAbsence(ninaId, monday, monday.plusDays(1), 201);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));

        String needs = needs(absence);
        assertEquals(List.of(monday.toString(), monday.plusDays(1).toString()), read(needs, "$[*].date"));
        assertEquals(List.of("AM", "AM"), read(needs, "$[*].shift"));
        assertEquals((int) assignment, (int) read(needs, "$[0].assignmentId"));
        assertEquals(2, (int) read(absences(supervisor), "$[0].withoutCover"));

        cover(admission, assignment, marcoId, monday, "AM", absence, 200);
        assertEquals(List.of("Marco Tester"), onDuty(admission, monday, "AM"));
        assertEquals("Nina Tester", read(board(monday, "AM"), "$.patients[0].onDuty[0].coveringFor"));
        assertEquals(List.of(), onDuty(admission, monday.plusDays(1), "AM"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday.plusDays(2), "AM"));
        assertEquals("Marco Tester", read(needs(absence), "$[0].nurse"));
        assertEquals(1, (int) read(absences(supervisor), "$[0].withoutCover"));
    }

    @Test
    void choosingAnotherNurseReplacesTheCover() throws Exception {
        long admission = admit();
        cover(admission, null, marcoId, monday, "AM", null, 200);
        String again = cover(admission, null, ninaId, monday, "AM", null, 200);
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday, "AM"));

        call(supervisor, HttpMethod.POST, "/api/nurse-covers/" + read(again, "$[0].id") + "/end", null, 200);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
        call(supervisor, HttpMethod.POST, "/api/nurse-covers/" + read(again, "$[0].id") + "/end", null, 409);
    }

    @Test
    void aCoverWhoIsAwayTooLeavesTheShiftOpenAgain() throws Exception {
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        long absence = nurseAbsence(ninaId, monday, monday, 201);
        cover(admission, assignment, marcoId, monday, "AM", absence, 200);

        long second = nurseAbsence(marcoId, monday, monday, 201);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
        assertEquals(List.of(monday.toString()), read(needs(second), "$[*].date"));
        assertNull(this.<Object>read(needs(second), "$[0].nurse"));
    }

    @Test
    void cancellingALeaveEndsItsCovers() throws Exception {
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        long absence = nurseAbsence(ninaId, monday, monday, 201);
        cover(admission, assignment, marcoId, monday, "AM", absence, 200);
        call(admin, HttpMethod.POST, "/api/staff-absences/" + absence + "/cancel", null, 200);
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday, "AM"));
        call(admin, HttpMethod.POST, "/api/staff-absences/" + absence + "/cancel", null, 409);
    }

    @Test
    void shorteningALeaveEndsTheCoversOfTheDaysTakenOff() throws Exception {
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        long absence = nurseAbsence(ninaId, monday, monday.plusDays(1), 201);
        cover(admission, assignment, marcoId, monday, "AM", absence, 200);
        cover(admission, assignment, marcoId, monday.plusDays(1), "AM", absence, 200);
        call(admin, HttpMethod.PUT, "/api/staff-absences/" + absence, absenceBody("nurseProfileId", ninaId, monday, monday), 200);
        assertEquals(List.of("Marco Tester"), onDuty(admission, monday, "AM"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday.plusDays(1), "AM"));
    }

    @Test
    void onlySomeoneWhoCanTakeTheShiftCovers() throws Exception {
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        cover(admission, assignment, ninaId, monday, "AM", null, 409);
        cover(admission, assignment, marcoId, monday, "PM", null, 400);
        cover(admission, null, marcoId, LocalDate.now().minusDays(3), "AM", null, 400);
        nurseAbsence(marcoId, monday, monday, 201);
        cover(admission, assignment, marcoId, monday, "AM", null, 409);
        call(supervisor, HttpMethod.POST, "/api/nurse-covers", "{\"entries\":[]}", 400);
        call(marco, HttpMethod.POST, "/api/nurse-covers", """
                {"entries":[{"admissionId":%d,"nurseProfileId":%d,"date":"%s","shift":"PM"}]}""".formatted(admission, ninaId, monday), 403);
    }

    @Test
    void endingTheAssignmentAlsoEndsItsCovers() throws Exception {
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        cover(admission, assignment, marcoId, monday, "AM", null, 200);
        call(supervisor, HttpMethod.POST, "/api/nurse-assignments/" + assignment + "/end", null, 200);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
    }

    @Test
    void theCoverNurseHasTheTasksOfThePatient() throws Exception {
        LocalDateTime now = LocalDateTime.now();
        LocalDate today = NursingSchedule.shiftDay(now);
        String shift = NursingSchedule.shiftAt(now);
        long admission = admit();
        long assignment = assign(admission, ninaId, shift, 201);
        long task = task(admission, "Check IV line", now.minusMinutes(1), "Once");
        long absence = nurseAbsence(ninaId, today, today, 201);
        cover(admission, assignment, marcoId, today, shift, absence, 200);

        String mine = call(marco, HttpMethod.GET, "/api/nursing-tasks?nurseProfileId=" + marcoId, null, 200);
        assertEquals(List.of(List.of("Marco Tester")), read(mine, "$[?(@.id == " + task + ")].nurses"));
        String list = call(marco, HttpMethod.GET, "/api/nursing-tasks/shift-list?nurseProfileId=%d&date=%s&shift=%s"
                .formatted(marcoId, today, shift), null, 200);
        assertEquals(1, (int) read(list, "$.patients.length()"));
        String hers = call(nina, HttpMethod.GET, "/api/nursing-tasks/shift-list?nurseProfileId=%d&date=%s&shift=%s"
                .formatted(ninaId, today, shift), null, 200);
        assertEquals(0, (int) read(hers, "$.patients.length()"));
        call(marco, HttpMethod.POST, "/api/nursing-tasks/" + task + "/records",
                "{\"dueAt\":\"%s\",\"done\":true,\"performedAt\":\"%s\"}".formatted(read(mine, "$[0].dueAt"), now), 201);

        assertEquals(1, (int) read(call(marco, HttpMethod.GET, "/api/admissions?nurseId=" + marcoId, null, 200), "$.totalItems"));
        assertEquals(List.of("Marco Tester"), read(call(marco, HttpMethod.GET, "/api/admissions/" + admission, null, 200), "$.nursesOnDuty"));
    }

    @Test
    void nursesSeeTheirOwnShiftsWithTheirPatients() throws Exception {
        schedule(marcoId, LocalDate.now(), "{\"MON\":\"PM\"}");
        long admission = admit();
        long assignment = assign(admission, ninaId, "AM", 201);
        cover(admission, assignment, marcoId, monday, "AM", null, 200);
        String day = "$.days[?(@.date == '" + monday + "')]";
        String mine = call(marco, HttpMethod.GET, "/api/nurse-schedules/mine", null, 200);
        assertEquals(List.of("AM", "PM"), read(mine, day + ".shifts[*].shift"));
        assertEquals(List.of("Nina Tester"), read(mine, day + ".shifts[*].patients[*].coveringFor"));
        nurseAbsence(marcoId, monday, monday, 201);
        assertEquals(List.of(true), read(call(marco, HttpMethod.GET, "/api/nurse-schedules/mine", null, 200), day + ".away"));
    }

    // Asking for leave

    @Test
    void aRequestCountsOnlyAfterAnAdminApprovesIt() throws Exception {
        long admission = admit();
        assign(admission, ninaId, "AM", 201);
        long request = askForLeave(nina, monday, monday, 201);
        assertEquals("REQUESTED", read(myLeave(nina), "$[0].status"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday, "AM"));

        List<Long> approvers = userRepository.findActiveIdsAllowed("STAFF_LEAVE", "MANAGE");
        assertTrue(approvers.contains(admin.getId()));
        assertFalse(approvers.contains(supervisor.getId()));
        String waiting = call(admin, HttpMethod.GET, "/api/staff-absences?show=REQUESTED", null, 200);
        assertEquals(List.of(1), read(waiting, "$[?(@.id == " + request + ")].withoutCover"));
        assertEquals(List.of(), read(absences(supervisor), "$[*].id"));
        call(supervisor, HttpMethod.GET, "/api/staff-absences/" + request + "/cover-needs", null, 409);
        call(supervisor, HttpMethod.POST, "/api/staff-absences/" + request + "/approve", null, 403);
        call(nina, HttpMethod.POST, "/api/staff-absences/" + request + "/approve", null, 403);

        assertEquals("ACTIVE", read(call(admin, HttpMethod.POST, "/api/staff-absences/" + request + "/approve", null, 200), "$.status"));
        assertEquals("ACTIVE", read(myLeave(nina), "$[0].status"));
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
        assertEquals(1, (int) read(needs(request), "$.length()"));
        call(admin, HttpMethod.POST, "/api/staff-absences/" + request + "/approve", null, 409);
    }

    @Test
    void aDeclinedRequestGivesTheReasonAndCanBeAskedAgain() throws Exception {
        long request = askForLeave(nina, monday, monday, 201);
        askForLeave(nina, monday, monday.plusDays(1), 409);
        String decline = "/api/staff-absences/" + request + "/decline";
        call(admin, HttpMethod.POST, decline, "{\"reason\":\" \"}", 400);
        call(supervisor, HttpMethod.POST, decline, "{\"reason\":\"Short of nurses\"}", 403);
        call(admin, HttpMethod.POST, decline, "{\"reason\":\"Short of nurses\"}", 200);
        assertEquals("DECLINED", read(myLeave(nina), "$[0].status"));
        assertEquals("Short of nurses", read(myLeave(nina), "$[0].declineReason"));
        assertEquals(List.of((int) request), read(call(supervisor, HttpMethod.GET, "/api/staff-absences?show=CANCELLED", null, 200),
                "$[?(@.nurseProfileId == " + ninaId + ")].id"));
        askForLeave(nina, monday, monday, 201);
    }

    @Test
    void staffTakeBackOnlyTheirOwnRequestAndOnlyWhileItWaits() throws Exception {
        long request = askForLeave(nina, monday, monday, 201);
        String cancel = "/api/staff-absences/mine/" + request + "/cancel";
        call(marco, HttpMethod.POST, cancel, null, 404);
        call(nina, HttpMethod.POST, cancel, null, 200);
        call(nina, HttpMethod.POST, cancel, null, 409);

        long approved = askForLeave(nina, monday, monday, 201);
        call(admin, HttpMethod.POST, "/api/staff-absences/" + approved + "/approve", null, 200);
        call(nina, HttpMethod.POST, "/api/staff-absences/mine/" + approved + "/cancel", null, 409);
        call(frontDesk, HttpMethod.GET, "/api/staff-absences/mine", null, 403);
    }

    @Test
    void aSupervisorAsksForLeaveButReportsAnEmergencyAtOnce() throws Exception {
        LocalDate today = NursingSchedule.shiftDay(LocalDateTime.now());
        String asked = call(supervisor, HttpMethod.POST, "/api/staff-absences", absenceBody("nurseProfileId", ninaId, monday, monday), 201);
        assertEquals("REQUESTED", read(asked, "$.status"));
        call(supervisor, HttpMethod.PUT, "/api/staff-absences/" + id(asked), absenceBody("nurseProfileId", ninaId, monday, monday.plusDays(1)), 200);

        String url = "/api/staff-absences";
        String reported = call(supervisor, HttpMethod.POST, url, emergencyBody(marcoId, today, today), 201);
        assertEquals("ACTIVE", read(reported, "$.status"));
        call(supervisor, HttpMethod.PUT, url + "/" + id(reported), emergencyBody(marcoId, today, today.plusDays(1)), 200);
        call(supervisor, HttpMethod.PUT, url + "/" + id(reported), absenceBody("nurseProfileId", marcoId, today, monday.plusDays(9)), 403);
        call(supervisor, HttpMethod.POST, url, emergencyBody(marcoId, today.plusDays(9), today.plusDays(9)), 400);

        call(admin, HttpMethod.POST, url + "/" + id(asked) + "/approve", null, 200);
        call(supervisor, HttpMethod.PUT, url + "/" + id(asked), absenceBody("nurseProfileId", ninaId, monday, monday), 403);
        call(supervisor, HttpMethod.POST, url + "/" + id(asked) + "/cancel", null, 403);
    }

    @Test
    void aDoctorCanBeBookedUntilTheirLeaveIsApproved() throws Exception {
        clinicEveryDay(doctorId);
        long patient = registerPatient();
        long request = askForLeave(doctor, monday, monday, 201);
        book(patient, monday, 201);
        assertEquals(List.of(1), read(call(admin, HttpMethod.GET, "/api/staff-absences?show=REQUESTED", null, 200),
                "$[?(@.id == " + request + ")].toMove"));
        assertEquals(List.of(), read(call(supervisor, HttpMethod.GET, "/api/staff-absences?show=REQUESTED", null, 200),
                "$[?(@.id == " + request + ")]"));
        call(admin, HttpMethod.POST, "/api/staff-absences/" + request + "/approve", null, 200);
        assertEquals(0, (int) read(call(frontDesk, HttpMethod.GET, "/api/doctors/" + doctorId + "/slots?date=" + monday, null, 200), "$.length()"));
    }

    // One ward for each nurse

    @Test
    void aNurseTakesOnlyPatientsOfTheirWard() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        Room other = otherRoom();
        long admission = admit(other);
        assign(admission, ninaId, "AM", 409);
        cover(admission, null, ninaId, monday, "AM", null, 409);
        assertEquals(List.of(), read(candidates("admissionId=" + admission), "$.nurses[?(@.nurseProfileId == " + ninaId + ")]"));
        assertEquals(1, (int) this.<List<Object>>read(candidates("wardId=" + wardId), "$.nurses[?(@.nurseProfileId == " + ninaId + ")]").size());

        // The supervisor can lend the nurse to the other ward for one day.
        call(supervisor, HttpMethod.PUT, "/api/nurses/" + ninaId + "/days/" + monday,
                "{\"shift\":\"AM\",\"wardId\":%d}".formatted(other.getWard().getId()), 200);
        cover(admission, null, ninaId, monday, "AM", null, 200);
        cover(admission, null, ninaId, monday.plusDays(1), "AM", null, 409);
    }

    @Test
    void aNurseLentToAnotherWardDoesNotHaveTheirOwnPatientsThatDay() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        long admission = admit();
        assign(admission, ninaId, "AM", 201);
        call(supervisor, HttpMethod.PUT, "/api/nurses/" + ninaId + "/days/" + monday,
                "{\"shift\":\"AM\",\"wardId\":%d}".formatted(otherRoom().getWard().getId()), 200);
        assertEquals(List.of(), onDuty(admission, monday, "AM"));
        assertEquals(List.of("Nina Tester"), onDuty(admission, monday.plusDays(1), "AM"));
    }

    @Test
    void aPatientWhoMovesToAnotherWardGetsNewNurses() throws Exception {
        schedule(ninaId, LocalDate.now(), WEEKDAY_MORNINGS);
        long admission = admit();
        assign(admission, ninaId, "AM", 201);
        cover(admission, null, marcoId, monday, "PM", null, 200);

        transfer(admission, newBed(room));
        assertEquals(1, activeNurses(admission));
        transfer(admission, newBed(otherRoom()));
        assertEquals(0, activeNurses(admission));
        String board = call(supervisor, HttpMethod.GET, "/api/nurse-assignments/board?date=%s&shift=PM".formatted(monday), null, 200);
        assertEquals(List.of(), read(board, "$.patients[?(@.admissionId == " + admission + ")].onDuty[*].nurse"));
    }

    // Leave of doctors

    @Test
    void aDoctorCannotBeBookedWhileAway() throws Exception {
        clinicEveryDay(doctorId);
        String slots = "/api/doctors/" + doctorId + "/slots?date=";
        assertTrue((int) read(call(frontDesk, HttpMethod.GET, slots + monday, null, 200), "$.length()") > 0);
        long absence = doctorAbsence(monday, monday, 201);

        assertEquals(0, (int) read(call(frontDesk, HttpMethod.GET, slots + monday, null, 200), "$.length()"));
        long patient = registerPatient();
        book(patient, monday, 409);
        book(patient, monday.plusDays(1), 201);
        String guest = "/api/public/booking/departments/%d/slots?doctorId=%d&date=".formatted(departmentId(), doctorId);
        assertEquals(0, (int) read(call(null, HttpMethod.GET, guest + monday, null, 200), "$.length()"));
        assertTrue((int) read(call(null, HttpMethod.GET, guest + monday.plusDays(1), null, 200), "$.length()") > 0);
        assertEquals(List.of(monday.toString()),
                read(call(frontDesk, HttpMethod.GET, "/api/doctors/absences", null, 200), "$[?(@.doctorProfileId == " + doctorId + ")].firstDay"));

        call(admin, HttpMethod.POST, "/api/staff-absences/" + absence + "/cancel", null, 200);
        book(patient, monday, 201);
    }

    @Test
    void bookedVisitsStayAndAreListedToMove() throws Exception {
        clinicEveryDay(doctorId);
        long patient = registerPatient();
        long appointment = book(patient, monday, 201);
        book(patient, monday.plusDays(1), 201);
        long absence = doctorAbsence(monday, monday, 201);

        String toMove = "/api/appointments?toMove=true&doctorId=" + doctorId;
        String listed = call(frontDesk, HttpMethod.GET, toMove, null, 200);
        assertEquals(List.of((int) appointment), read(listed, "$.items[*].id"));
        assertEquals(true, read(listed, "$.items[0].doctorAway"));
        assertEquals("CONFIRMED", read(listed, "$.items[0].status"));
        assertEquals(1, (int) read(absences(admin), "$[0].toMove"));

        call(frontDesk, HttpMethod.POST, "/api/appointments/" + appointment + "/reschedule",
                "{\"doctorProfileId\":%d,\"date\":\"%s\",\"time\":\"09:00\",\"reason\":\"DOCTOR_UNAVAILABLE\"}"
                        .formatted(doctorId, monday.plusDays(2)), 200);
        assertEquals(0, (int) read(call(frontDesk, HttpMethod.GET, toMove, null, 200), "$.totalItems"));
        assertEquals(0, (int) read(absences(admin), "$[0].toMove"));
        assertTrue(absence > 0);
    }

    // Who may record leave

    @Test
    void supervisorsSeeOnlyNursesAndAdminsSeeEveryone() throws Exception {
        nurseAbsence(ninaId, monday, monday, 201);
        call(supervisor, HttpMethod.POST, "/api/staff-absences", absenceBody("doctorProfileId", doctorId, monday, monday), 403);
        doctorAbsence(monday, monday, 201);
        assertEquals(List.of("NURSE"), read(absences(supervisor), "$[*].kind"));
        assertEquals(2, (int) read(absences(admin), "$.length()"));
        call(nina, HttpMethod.GET, "/api/staff-absences", null, 403);
        call(frontDesk, HttpMethod.GET, "/api/staff-absences", null, 403);
    }

    @Test
    void leaveIsCheckedBeforeItIsSaved() throws Exception {
        nurseAbsence(ninaId, monday, monday.plusDays(2), 201);
        nurseAbsence(ninaId, monday.plusDays(2), monday.plusDays(4), 409);
        nurseAbsence(ninaId, monday.plusDays(3), monday.plusDays(4), 201);
        nurseAbsence(marcoId, monday.plusDays(1), monday, 400);
        nurseAbsence(marcoId, LocalDate.now().minusDays(9), LocalDate.now().minusDays(5), 400);
        call(supervisor, HttpMethod.POST, "/api/staff-absences",
                "{\"type\":\"EMERGENCY\",\"firstDay\":\"%s\",\"lastDay\":\"%s\"}".formatted(monday, monday), 400);
    }

    // Helpers

    private String scheduleBody(LocalDate startsOn, String days) {
        return "{\"wardId\":%d,\"startsOn\":\"%s\",\"days\":%s}".formatted(wardId, startsOn, days);
    }

    private void schedule(long nurseId, LocalDate startsOn, String days) throws Exception {
        call(supervisor, HttpMethod.POST, "/api/nurses/" + nurseId + "/schedules", scheduleBody(startsOn, days), 201);
    }

    private String shiftOn(long nurseId, LocalDate date) throws Exception {
        String week = call(supervisor, HttpMethod.GET, "/api/nurse-schedules?from=" + date, null, 200);
        List<String> shift = read(week, "$.nurses[?(@.nurseProfileId == " + nurseId + ")].days[0].shift");
        return shift.getFirst();
    }

    private long assign(long admission, long nurseId, String shift, int status) throws Exception {
        String saved = call(supervisor, HttpMethod.POST, "/api/admissions/" + admission + "/nurses",
                "{\"nurseProfileId\":%d,\"shift\":\"%s\"}".formatted(nurseId, shift), status);
        return status == 201 ? id(saved) : 0;
    }

    private String board(LocalDate date, String shift) throws Exception {
        return call(supervisor, HttpMethod.GET, "/api/nurse-assignments/board?wardId=%d&date=%s&shift=%s".formatted(wardId, date, shift), null, 200);
    }

    private List<String> onDuty(long admission, LocalDate date, String shift) throws Exception {
        return read(board(date, shift), "$.patients[?(@.admissionId == " + admission + ")].onDuty[*].nurse");
    }

    private String cover(long admission, Long assignment, long nurseId, LocalDate date, String shift, Long absence, int status) throws Exception {
        return call(supervisor, HttpMethod.POST, "/api/nurse-covers", """
                {"absenceId":%s,"entries":[{"admissionId":%d,"assignmentId":%s,"nurseProfileId":%d,"date":"%s","shift":"%s"}]}"""
                .formatted(absence, admission, assignment, nurseId, date, shift), status);
    }

    private String absenceBody(String profile, long id, LocalDate first, LocalDate last) {
        return "{\"%s\":%d,\"type\":\"LEAVE\",\"firstDay\":\"%s\",\"lastDay\":\"%s\",\"note\":\"Approved\"}".formatted(profile, id, first, last);
    }

    private long nurseAbsence(long nurseId, LocalDate first, LocalDate last, int status) throws Exception {
        String saved = call(admin, HttpMethod.POST, "/api/staff-absences", absenceBody("nurseProfileId", nurseId, first, last), status);
        return status == 201 ? id(saved) : 0;
    }

    private long doctorAbsence(LocalDate first, LocalDate last, int status) throws Exception {
        return id(call(admin, HttpMethod.POST, "/api/staff-absences", absenceBody("doctorProfileId", doctorId, first, last), status));
    }

    private String absences(User actor) throws Exception {
        return call(actor, HttpMethod.GET, "/api/staff-absences", null, 200);
    }

    private String needs(long absence) throws Exception {
        return call(supervisor, HttpMethod.GET, "/api/staff-absences/" + absence + "/cover-needs", null, 200);
    }

    private long task(long admission, String name, LocalDateTime dueAt, String frequency) throws Exception {
        return id(call(supervisor, HttpMethod.POST, "/api/admissions/" + admission + "/nursing-tasks",
                "{\"task\":\"%s\",\"dueAt\":\"%s\",\"frequency\":\"%s\"}".formatted(name, dueAt, frequency), 201));
    }

    private void clinicEveryDay(long doctorProfileId) throws Exception {
        call(admin, HttpMethod.POST, "/api/doctors/" + doctorProfileId + "/schedules",
                "{\"days\":[\"MON\",\"TUE\",\"WED\",\"THU\",\"FRI\",\"SAT\",\"SUN\"],\"startTime\":\"08:00\",\"endTime\":\"12:00\",\"slotMinutes\":30,\"active\":true}", 201);
    }

    private long book(long patient, LocalDate date, int status) throws Exception {
        String saved = call(frontDesk, HttpMethod.POST, "/api/appointments", """
                {"patientId":%d,"doctorProfileId":%d,"date":"%s","time":"08:30","type":"CONSULTATION","source":"FRONT_DESK","reason":"Check-up"}"""
                .formatted(patient, doctorId, date), status);
        return status == 201 ? id(saved) : 0;
    }

    private long registerPatient() throws Exception {
        return id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"Ricardo\",\"lastName\":\"Santos\",\"dateOfBirth\":\"1959-04-12\",\"sex\":\"MALE\",\"phone\":\"0917 555 2184\"}", 201));
    }

    private long askForLeave(User staff, LocalDate first, LocalDate last, int status) throws Exception {
        String saved = call(staff, HttpMethod.POST, "/api/staff-absences/mine",
                "{\"firstDay\":\"%s\",\"lastDay\":\"%s\",\"note\":\"Family event\"}".formatted(first, last), status);
        return status == 201 ? id(saved) : 0;
    }

    private String myLeave(User staff) throws Exception {
        return call(staff, HttpMethod.GET, "/api/staff-absences/mine", null, 200);
    }

    private String emergencyBody(long nurseId, LocalDate first, LocalDate last) {
        return absenceBody("nurseProfileId", nurseId, first, last).replace("LEAVE", "EMERGENCY");
    }

    private String candidates(String of) throws Exception {
        return call(supervisor, HttpMethod.GET, "/api/nurse-assignments/candidates?%s&date=%s&shift=AM".formatted(of, monday), null, 200);
    }

    private Room otherRoom() {
        Ward ward = wardRepository.save(Ward.builder().name("Other ward " + UUID.randomUUID()).build());
        return roomRepository.save(Room.builder().ward(ward).number("1").build());
    }

    private long newBed(Room in) {
        return bedRepository.save(Bed.builder().room(roomRepository.getReferenceById(in.getId()))
                .number(UUID.randomUUID().toString().substring(0, 8)).build()).getId();
    }

    private void transfer(long admission, long bed) throws Exception {
        call(admissionStaff, HttpMethod.POST, "/api/admissions/" + admission + "/transfer",
                "{\"bedId\":%d,\"reason\":\"Closer monitoring\"}".formatted(bed), 200);
    }

    private int activeNurses(long admission) throws Exception {
        return read(call(supervisor, HttpMethod.GET, "/api/admissions/" + admission, null, 200), "$.nurses.length()");
    }

    private long admit() throws Exception {
        return admit(room);
    }

    private long admit(Room in) throws Exception {
        long bed = newBed(in);
        return id(call(admissionStaff, HttpMethod.POST, "/api/admissions",
                "{\"patientId\":%d,\"attendingDoctorId\":%d,\"bedId\":%d,\"wardId\":%d}".formatted(registerPatient(), doctorId, bed, in.getWard().getId()), 201));
    }

    private long departmentId() {
        return departmentRepository.findAll().getFirst().getId();
    }

    private User createUser(String role, String firstName) {
        Employee employee = employeeRepository.save(Employee.builder().firstName(firstName).lastName("Tester")
                .department(departmentRepository.findAll().getFirst()).employmentStatus("ACTIVE").build());
        return userRepository.save(User.builder().email(UUID.randomUUID() + "@test.local").passwordHash("not-used")
                .employee(employee).role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private String call(User actor, HttpMethod method, String url, String body, int expectedStatus) throws Exception {
        entityManager.flush();
        entityManager.clear();
        var builder = request(method, url).with(csrf());
        if (actor != null) {
            builder.with(user(UserPrincipal.fromUser(actor)));
        }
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
