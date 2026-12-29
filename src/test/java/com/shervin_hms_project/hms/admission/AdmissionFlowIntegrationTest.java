package com.shervin_hms_project.hms.admission;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.entity.Bed;
import com.shervin_hms_project.hms.entity.Department;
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
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdmissionFlowIntegrationTest {

    @Autowired private JdbcTemplate jdbc;
    @Autowired private MockMvc mockMvc;
    @Autowired private BedRepository bedRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private NurseProfileRepository nurseProfileRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private RoomRepository roomRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private WardRepository wardRepository;

    private User doctor;
    private User otherDoctor;
    private User nurse;
    private User supervisor;
    private User admissionStaff;
    private User frontDesk;
    private long doctorId;
    private long nurseId;
    private Department department;
    private Ward ward;

    @BeforeEach
    void setUp() {
        department = departmentRepository.findAll().getFirst();
        doctor = createUser("DOCTOR");
        otherDoctor = createUser("DOCTOR");
        nurse = createUser("NURSE");
        supervisor = createUser("SUPERVISOR");
        admissionStaff = createUser("ADMISSION");
        frontDesk = createUser("FRONT_DESK");
        doctorId = doctorProfileRepository.save(DoctorProfile.builder().employee(doctor.getEmployee()).build()).getId();
        doctorProfileRepository.save(DoctorProfile.builder().employee(otherDoctor.getEmployee()).build());
        nurseId = nurseProfileRepository.save(NurseProfile.builder().employee(nurse.getEmployee()).build()).getId();
        ward = wardRepository.save(Ward.builder().name("Test ward " + UUID.randomUUID()).build());
    }

    @Test
    void aRequestGetsABedAndBecomesAnAdmission() throws Exception {
        long patient = registerPatient("Reyes" + System.nanoTime());
        long bed = createBed();
        long otherBed = createBed();
        String body = """
                {"patientId":%d,"departmentId":%d,"reason":"Dehydration","provisionalDiagnosis":"Gastroenteritis",
                 "requestedWardId":%d,"levelOfCare":"ISOLATION","priority":"URGENT","instructions":"Contact precautions"}"""
                .formatted(patient, department.getId(), ward.getId());
        String created = call(doctor, HttpMethod.POST, "/api/admission-requests", body, 201);
        assertEquals("DOCTOR Tester", read(created, "$.requestingDoctor"));
        assertEquals("ISOLATION", read(created, "$.levelOfCare"));
        call(doctor, HttpMethod.POST, "/api/admission-requests", body, 409);
        call(otherDoctor, HttpMethod.POST, "/api/admission-requests",
                body.replace("{\"patientId\"", "{\"requestingDoctorId\":" + doctorId + ",\"patientId\""), 400);

        String url = "/api/admission-requests/" + id(created);
        String reserve = "{\"bedId\":%d}".formatted(bed);
        call(doctor, HttpMethod.PUT, url + "/reserved-bed", reserve, 403);
        assertEquals((int) bed, (int) read(call(admissionStaff, HttpMethod.PUT, url + "/reserved-bed", reserve, 200), "$.reservedBed.bedId"));

        String beds = call(admissionStaff, HttpMethod.GET, "/api/wards/" + ward.getId() + "/beds", null, 200);
        assertEquals(1, (int) read(beds, "$.ward.reserved"));
        assertEquals(1, (int) read(beds, "$.ward.available"));
        String nurseView = call(nurse, HttpMethod.GET, "/api/wards/" + ward.getId() + "/beds", null, 200);
        assertEquals(List.of(), read(nurseView, "$.rooms[*].beds[*].reservation[?(@.patientName)]"));
        call(admissionStaff, HttpMethod.PATCH, "/api/beds/" + bed + "/status", "{\"status\":\"CLEANING\"}", 409);

        long walkIn = registerPatient("Lim");
        assertEquals("Bed is reserved for another patient",
                read(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(walkIn, bed, null), 409), "$.message"));
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(walkIn, otherBed, id(created)), 400);

        String admitted = call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(patient, bed, id(created)), 201);
        assertEquals("Dehydration", read(admitted, "$.reason"));
        assertEquals("Contact precautions", read(admitted, "$.instructions"));
        assertEquals(department.getName(), read(admitted, "$.department"));
        String done = call(doctor, HttpMethod.GET, url, null, 200);
        assertEquals("FULFILLED", read(done, "$.status"));
        assertNull(read(done, "$.reservedBed"));
        assertEquals((int) id(admitted), (int) read(done, "$.admissionId"));
        call(admissionStaff, HttpMethod.POST, url + "/cancel", "{\"reason\":\"Too late\"}", 409);
    }

    @Test
    void cancellingARequestFreesItsBed() throws Exception {
        long bed = createBed();
        String created = call(doctor, HttpMethod.POST, "/api/admission-requests",
                "{\"patientId\":%d,\"departmentId\":%d}".formatted(registerPatient("Santos"), department.getId()), 201);
        String url = "/api/admission-requests/" + id(created);
        call(admissionStaff, HttpMethod.PUT, url + "/reserved-bed", "{\"bedId\":%d}".formatted(bed), 200);
        call(doctor, HttpMethod.POST, url + "/cancel", "{\"reason\":\"No\"}", 403);
        call(admissionStaff, HttpMethod.POST, url + "/cancel", "{\"reason\":\"  \"}", 400);
        String cancelled = call(admissionStaff, HttpMethod.POST, url + "/cancel", "{\"reason\":\"Patient went home\"}", 200);
        assertEquals("CANCELLED", read(cancelled, "$.status"));
        assertEquals("Patient went home", read(cancelled, "$.cancelReason"));
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(registerPatient("Lim"), bed, null), 201);
        call(frontDesk, HttpMethod.GET, "/api/admission-requests", null, 403);
        assertEquals(List.of("CANCELLED"), read(call(doctor, HttpMethod.GET,
                "/api/admission-requests?status=CANCELLED&status=REJECTED&doctorId=" + doctorId, null, 200), "$.items[*].status"));
    }

    @Test
    void freeBedsShowWhereTheyAreAndWhoIsInTheRoom() throws Exception {
        jdbc.update("update beds set status = 'MAINTENANCE'");
        String freeBeds = "/api/admission-requests/free-beds";
        assertEquals(List.of(), read(call(admissionStaff, HttpMethod.GET, freeBeds, null, 200), "$.beds"));
        call(doctor, HttpMethod.GET, freeBeds, null, 403);

        long taken = createBed();
        Room room = bedRepository.findById(taken).orElseThrow().getRoom();
        long bed = bedRepository.save(Bed.builder().room(room).number("B").build()).getId();
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(registerPatient("Lim"), taken, null), 201);
        String free = call(admissionStaff, HttpMethod.GET, freeBeds, null, 200);
        assertEquals(List.of((int) bed), read(free, "$.beds[*].id"));
        assertEquals(ward.getName(), read(free, "$.beds[0].ward"));
        assertEquals(room.getNumber(), read(free, "$.beds[0].room"));
        assertEquals(1, this.<List<?>>read(free, "$.beds[0].roommates").size());

        long requestId = id(call(doctor, HttpMethod.POST, "/api/admission-requests",
                "{\"patientId\":%d,\"departmentId\":%d}".formatted(registerPatient("Cruz"), department.getId()), 201));
        call(admissionStaff, HttpMethod.PUT, "/api/admission-requests/" + requestId + "/reserved-bed", "{\"bedId\":%d}".formatted(bed), 200);
        assertEquals(List.of(), read(call(admissionStaff, HttpMethod.GET, freeBeds, null, 200), "$.beds"));
        assertEquals(List.of((int) bed),
                read(call(admissionStaff, HttpMethod.GET, freeBeds + "?requestId=" + requestId, null, 200), "$.beds[*].id"));
    }

    @Test
    void rejectingARequestFreesItsBedAndClosesIt() throws Exception {
        long patient = registerPatient("Ramos");
        long bed = createBed();
        long requestId = id(call(doctor, HttpMethod.POST, "/api/admission-requests",
                "{\"patientId\":%d,\"departmentId\":%d}".formatted(patient, department.getId()), 201));
        String url = "/api/admission-requests/" + requestId;
        call(admissionStaff, HttpMethod.PUT, url + "/reserved-bed", "{\"bedId\":%d}".formatted(bed), 200);
        call(doctor, HttpMethod.POST, url + "/reject", null, 403);
        String rejected = call(admissionStaff, HttpMethod.POST, url + "/reject", null, 200);
        assertEquals("REJECTED", read(rejected, "$.status"));
        assertNull(read(rejected, "$.reservedBed"));
        call(admissionStaff, HttpMethod.PUT, url + "/reserved-bed", "{\"bedId\":%d}".formatted(bed), 409);
        call(admissionStaff, HttpMethod.POST, url + "/reject", null, 409);
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(patient, bed, requestId), 400);
        call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(patient, bed, null), 201);
    }

    @Test
    void requestsAreFilteredByPatientPhysicianAndPriorityTogether() throws Exception {
        String lastName = "Filter" + System.nanoTime();
        String body = "{\"patientId\":%d,\"departmentId\":%d,\"priority\":\"%s\"}";
        long urgent = id(call(doctor, HttpMethod.POST, "/api/admission-requests",
                body.formatted(registerPatient(lastName), department.getId(), "URGENT"), 201));
        long low = id(call(doctor, HttpMethod.POST, "/api/admission-requests",
                body.formatted(registerPatient(lastName), department.getId(), "LOW"), 201));
        long other = id(call(otherDoctor, HttpMethod.POST, "/api/admission-requests",
                body.formatted(registerPatient(lastName), department.getId(), "URGENT"), 201));

        String url = "/api/admission-requests?status=REQUESTED&q=" + lastName.toUpperCase();
        assertEquals(List.of((int) other, (int) low, (int) urgent), requestIds(url));
        assertEquals(List.of((int) low, (int) urgent), requestIds(url + "&doctorId=" + doctorId));
        assertEquals(List.of((int) other, (int) urgent), requestIds(url + "&priority=URGENT"));
        assertEquals(List.of((int) urgent), requestIds(url + "&priority=URGENT&doctorId=" + doctorId));
        assertEquals(List.of(), requestIds(url + "&priority=HIGH"));
        call(admissionStaff, HttpMethod.GET, url + "&priority=SOON", null, 400);
    }

    private List<Integer> requestIds(String url) throws Exception {
        return read(call(admissionStaff, HttpMethod.GET, url, null, 200), "$.items[*].id");
    }

    @Test
    void aTransferKeepsTheBedHistoryAndSendsTheOldBedToCleaning() throws Exception {
        String lastName = "Uy" + System.nanoTime();
        long patient = registerPatient(lastName);
        long bed = createBed();
        long newBed = createBed();
        String base = "/api/admissions/" + id(call(admissionStaff, HttpMethod.POST, "/api/admissions", admission(patient, bed, null), 201));
        call(supervisor, HttpMethod.POST, base + "/nurses", "{\"nurseProfileId\":%d,\"shift\":\"AM\"}".formatted(nurseId), 201);

        String transfer = "{\"bedId\":%d,\"reason\":\"Closer to the nurse station\"}";
        call(nurse, HttpMethod.POST, base + "/transfer", transfer.formatted(newBed), 403);
        call(admissionStaff, HttpMethod.POST, base + "/transfer", transfer.formatted(bed), 400);
        call(admissionStaff, HttpMethod.POST, base + "/transfer", "{\"bedId\":%d,\"reason\":\" \"}".formatted(newBed), 400);
        assertEquals((int) newBed, (int) read(call(admissionStaff, HttpMethod.POST, base + "/transfer", transfer.formatted(newBed), 200), "$.location.bedId"));

        String history = call(nurse, HttpMethod.GET, base + "/beds", null, 200);
        assertEquals(2, (int) read(history, "$.length()"));
        assertEquals("Closer to the nurse station", read(history, "$[0].reason"));
        assertNull(read(history, "$[0].endedAt"));
        assertEquals((int) bed, (int) read(history, "$[1].location.bedId"));
        assertEquals("Bed is not available",
                read(call(admissionStaff, HttpMethod.POST, base + "/transfer", transfer.formatted(bed), 409), "$.message"));

        String today = java.time.LocalDate.now().toString();
        for (String filter : List.of("q=" + lastName.toLowerCase(), "patientId=" + patient, "nurseId=" + nurseId, "wardId=" + ward.getId(),
                "doctorId=" + doctorId + "&status=ADMITTED&admittedOn=" + today)) {
            String list = call(supervisor, HttpMethod.GET, "/api/admissions?" + filter, null, 200);
            assertEquals(1, (int) read(list, "$.totalItems"), filter);
            assertEquals("NURSE Tester", read(list, "$.items[0].nurses[0].nurse"));
        }
        assertEquals(0, (int) read(call(supervisor, HttpMethod.GET, "/api/admissions?status=DISCHARGED&patientId=" + patient, null, 200), "$.totalItems"));
        call(frontDesk, HttpMethod.GET, "/api/admissions", null, 403);
    }

    @Test
    void pickersListNamesOnlyForStaffWhoNeedThem() throws Exception {
        List<Integer> doctors = read(call(admissionStaff, HttpMethod.GET, "/api/doctors", null, 200), "$[*].id");
        assertEquals(true, doctors.contains((int) doctorId));
        call(frontDesk, HttpMethod.GET, "/api/departments", null, 200);
        call(frontDesk, HttpMethod.GET, "/api/nurses", null, 403);
        List<Integer> wards = read(call(doctor, HttpMethod.GET, "/api/ward-options", null, 200), "$[*].id");
        assertEquals(true, wards.contains(ward.getId().intValue()));
        call(doctor, HttpMethod.GET, "/api/wards", null, 403);
        call(frontDesk, HttpMethod.GET, "/api/ward-options", null, 403);
        List<Integer> nurses = read(call(supervisor, HttpMethod.GET, "/api/nurses", null, 200), "$[*].id");
        assertEquals(true, nurses.contains((int) nurseId));
    }

    private String admission(long patientId, long bedId, Long requestId) {
        return "{\"patientId\":%d,\"attendingDoctorId\":%d,\"bedId\":%d,\"wardId\":%d,\"admissionRequestId\":%s}"
                .formatted(patientId, doctorId, bedId, ward.getId(), requestId);
    }

    private long registerPatient(String lastName) throws Exception {
        return id(call(frontDesk, HttpMethod.POST, "/api/patients",
                "{\"firstName\":\"Ana\",\"lastName\":\"%s\",\"dateOfBirth\":\"1990-01-02\",\"sex\":\"FEMALE\",\"phone\":\"0917\"}".formatted(lastName), 201));
    }

    private long createBed() {
        Room room = roomRepository.save(Room.builder().ward(ward).number(UUID.randomUUID().toString().substring(0, 8)).build());
        return bedRepository.save(Bed.builder().room(room).number("A").build()).getId();
    }

    private User createUser(String roleName) {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName(roleName).lastName("Tester").employmentStatus("ACTIVE").build());
        return userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash("not-used").employee(employee)
                .role(roleRepository.findByName(roleName).orElseThrow()).build());
    }

    private long id(String json) {
        return ((Number) read(json, "$.id")).longValue();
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

    private <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
