package com.shervin_hms_project.hms.document;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.audit.AuditLog;
import com.shervin_hms_project.hms.audit.AuditLogRepository;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.repository.DocumentRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.PatientRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import jakarta.persistence.EntityManager;
import org.junit.jupiter.api.BeforeEach;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.context.annotation.Import;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.Comparator;
import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

/** Runs the real endpoints with files in memory. Every test is rolled back. */
@SpringBootTest
@AutoConfigureMockMvc
@Transactional
@Import(FakeStorage.Config.class)
abstract class DocumentTestBase {

    static final String DOCUMENTS = "/api/documents";

    @Autowired MockMvc mockMvc;
    @Autowired FakeStorage storage;
    @Autowired DocumentRepository documentRepository;
    @Autowired PatientRepository patientRepository;
    @Autowired EmployeeRepository employeeRepository;
    @Autowired UserRepository userRepository;
    @Autowired RoleRepository roleRepository;
    @Autowired AuditLogRepository auditLogRepository;
    @Autowired EntityManager entityManager;

    User admin;
    User doctor;
    User nurse;
    User frontDesk;
    User admissionStaff;
    Patient patient;
    Patient otherPatient;

    @BeforeEach
    void createPeople() {
        storage.files.clear();
        storage.deleted.clear();
        storage.ready = true;
        admin = createUser("ADMIN");
        doctor = createUser("DOCTOR");
        nurse = createUser("NURSE");
        frontDesk = createUser("FRONT_DESK");
        admissionStaff = createUser("ADMISSION");
        patient = createPatient("Liza");
        otherPatient = createPatient("Ramil");
    }

    Patient createPatient(String firstName) {
        Patient saved = patientRepository.saveAndFlush(Patient.builder().patientNo(UUID.randomUUID().toString().substring(0, 20))
                .firstName(firstName).lastName("Fernando").dateOfBirth(LocalDate.of(1985, 3, 9)).sex(Sex.FEMALE).phone("0917").build());
        saved.setPatientNo("PT-%06d".formatted(saved.getId()));
        return patientRepository.saveAndFlush(saved);
    }

    User createUser(String role) {
        Employee employee = employeeRepository.saveAndFlush(Employee.builder().firstName(role).lastName("Tester")
                .employeeNo("T-" + UUID.randomUUID().toString().substring(0, 8)).employmentStatus("ACTIVE").build());
        return userRepository.saveAndFlush(User.builder().email(UUID.randomUUID() + "@test.local").passwordHash("x")
                .employee(employee).role(roleRepository.findByName(role).orElseThrow()).build());
    }

    static String file(String type, String name, String contentType, long size) {
        return "{\"type\":\"%s\",\"fileName\":\"%s\",\"contentType\":\"%s\",\"size\":%d}".formatted(type, name, contentType, size);
    }

    static String ofPatient(Patient owner) {
        return "\"patientId\":" + owner.getId();
    }

    static String ofEmployee(User owner) {
        return "\"employeeId\":" + owner.getEmployee().getId();
    }

    String requestUpload(User as, String owner, int expected, String... files) throws Exception {
        return call(as, HttpMethod.POST, DOCUMENTS + "/uploads",
                "{%s,\"files\":[%s]}".formatted(owner, String.join(",", files)), expected);
    }

    String complete(User as, String owner, String upload, int expected) throws Exception {
        return call(as, HttpMethod.POST, DOCUMENTS + "/uploads/" + read(upload, "$.batchId") + "/complete", "{" + owner + "}", expected);
    }

    void send(String upload, int index, String contentType, byte[] content) {
        storage.send(read(upload, "$.files[" + index + "].url"), contentType, content);
    }

    /** One file from start to end. Returns its ID. */
    String upload(User as, String owner, String type, String contentType, byte[] content) throws Exception {
        String upload = requestUpload(as, owner, 201, file(type, "secret-name.bin", contentType, content.length));
        send(upload, 0, contentType, content);
        assertEquals(1, (int) read(complete(as, owner, upload, 200), "$.saved"));
        return read(upload, "$.files[0].documentId");
    }

    /** What these tests wrote to the audit log about one person, oldest first. */
    List<AuditLog> auditOf(String entityType, Long entityId) {
        return auditLogRepository.findAll().stream()
                .filter(row -> entityType.equals(row.getEntityType()) && entityId.equals(row.getEntityId()))
                .sorted(Comparator.comparing(AuditLog::getId)).toList();
    }

    String call(User as, HttpMethod method, String url, String body, int expected) throws Exception {
        var call = request(method, url).with(user(UserPrincipal.fromUser(as))).with(csrf());
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(call).andReturn().getResponse();
        assertEquals(expected, response.getStatus(), method + " " + url + ": " + response.getContentAsString());
        // The next request reads from the database, as it does in the running app.
        entityManager.flush();
        entityManager.clear();
        return response.getContentAsString();
    }

    static <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
