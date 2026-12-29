package com.shervin_hms_project.hms.admin;

import com.jayway.jsonpath.JsonPath;
import com.shervin_hms_project.hms.audit.AuditLogRepository;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpMethod;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.transaction.annotation.Transactional;

import java.time.LocalDate;
import java.util.List;
import java.util.UUID;

import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;
import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.user;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.request;

@SpringBootTest
@AutoConfigureMockMvc
@Transactional
class AdministrationIntegrationTest {

    private static final String USERS = "/api/users";
    private static final String ROLES = "/api/admin/roles";
    private static final String AUDIT = "/api/audit-logs";
    private static final String EMPLOYEES = "/api/employees";
    private static final String DOCTOR = "{\"specialty\":\"Cardiology\",\"licenseNo\":\"L-1\"}";

    @Autowired private MockMvc mockMvc;
    @Autowired private AuditLogRepository auditLogRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private UserRepository userRepository;
    @Autowired private PasswordEncoder passwordEncoder;

    @Value("${app.accounts.default-password}")
    private String defaultPassword;

    private User superAdmin;
    private User admin;
    private User nurse;

    @BeforeEach
    void setUp() {
        superAdmin = createUser("SUPER_ADMIN");
        admin = createUser("ADMIN");
        nurse = createUser("NURSE");
    }

    @Test
    void aNewUserHasTheDefaultPasswordAndNoRoleUntilOneIsChosenUnderEmployees() throws Exception {
        String email = UUID.randomUUID() + "@test.local";
        call(admin, HttpMethod.POST, USERS, newUser(email), 403);
        call(nurse, HttpMethod.POST, USERS, newUser(email), 403);
        String created = call(superAdmin, HttpMethod.POST, USERS, newUser(email), 201);
        assertEquals("Lena Cruz", read(created, "$.displayName"));
        assertEquals("NO_ROLE", read(created, "$.role"));
        assertFalse(created.toLowerCase().contains("password"));
        call(superAdmin, HttpMethod.POST, USERS, newUser(email), 409);

        User account = userRepository.findByEmail(email).orElseThrow();
        assertTrue(passwordEncoder.matches(defaultPassword, account.getPasswordHash()));
        assertTrue(account.getMustChangePassword());
        call(account, HttpMethod.GET, "/api/dashboard", null, 403);
        account.setMustChangePassword(false);
        call(account, HttpMethod.GET, "/api/patients", null, 403);
        call(account, HttpMethod.GET, "/api/dashboard", null, 200);

        String employee = EMPLOYEES + "/" + account.getEmployee().getId();
        call(admin, HttpMethod.PATCH, employee + "/role", role("NO_ROLE"), 400);
        call(nurse, HttpMethod.PATCH, employee + "/role", role("DOCTOR"), 403);
        call(admin, HttpMethod.POST, doctorProfile(account), DOCTOR, 400);
        assertEquals("DOCTOR", read(call(admin, HttpMethod.PATCH, employee + "/role", role("DOCTOR"), 200), "$.roleName"));
        assertEquals("DOCTOR", read(call(admin, HttpMethod.GET, USERS + "/" + account.getId(), null, 200), "$.role"));

        call(admin, HttpMethod.POST, doctorProfile(account), DOCTOR, 201);
        String updated = call(admin, HttpMethod.PUT, doctorProfile(account), DOCTOR.replace("L-1", "L-2"), 200);
        assertEquals("L-2", read(updated, "$.licenseNo"));
        int profile = read(updated, "$.id");
        assertTrue(this.<List<Integer>>read(call(admin, HttpMethod.GET, "/api/doctors", null, 200), "$[*].id").contains(profile));

        String found = call(admin, HttpMethod.GET, EMPLOYEES + "?q=lena cruz&roleId=" + roleId("DOCTOR"), null, 200);
        assertTrue(this.<List<Integer>>read(found, "$.items[*].doctor.id").contains(profile));
        String users = call(admin, HttpMethod.GET, USERS + "?q=lena cruz&active=true&roleId=" + roleId("DOCTOR"), null, 200);
        assertTrue(this.<List<String>>read(users, "$.items[*].email").contains(email));
    }

    @Test
    void changingTheRoleOrStatusKeepsTheStaffProfileInStep() throws Exception {
        User account = createUser("DOCTOR");
        String employee = EMPLOYEES + "/" + account.getEmployee().getId();
        String status = USERS + "/" + account.getId() + "/status";
        call(admin, HttpMethod.PATCH, employee + "/role", role("DOCTOR"), 200);
        call(admin, HttpMethod.POST, doctorProfile(account), DOCTOR, 201);

        call(admin, HttpMethod.PATCH, status, "{\"active\":false}", 200);
        assertFalse((boolean) read(call(admin, HttpMethod.GET, employee, null, 200), "$.doctor.active"));
        call(admin, HttpMethod.PATCH, status, "{\"active\":true}", 200);
        assertTrue((boolean) read(call(admin, HttpMethod.GET, employee, null, 200), "$.doctor.active"));
        call(admin, HttpMethod.PATCH, status, "{}", 400);

        assertFalse((boolean) read(call(admin, HttpMethod.PATCH, employee + "/role", role("NURSE"), 200), "$.doctor.active"));
        call(admin, HttpMethod.POST, "/api/nurses/" + account.getEmployee().getId() + "/profile",
                "{\"licenseNo\":\"N-1\"}", 201);
        assertTrue((boolean) read(call(admin, HttpMethod.GET, employee, null, 200), "$.nurse.active"));
    }

    @Test
    void aNewEmployeeGetsANumber() throws Exception {
        String email = UUID.randomUUID() + "@test.local";
        call(superAdmin, HttpMethod.POST, USERS, newUser(email), 201);
        long employeeId = userRepository.findByEmail(email).orElseThrow().getEmployee().getId();
        assertEquals("EMP-%06d".formatted(employeeId), read(call(admin, HttpMethod.GET, EMPLOYEES + "/" + employeeId, null, 200), "$.employeeNo"));
    }

    @Test
    void oneSaveCoversTheRecordTheRoleAndTheProfile() throws Exception {
        String own = EMPLOYEES + "/" + nurse.getEmployee().getId();
        String save = "{\"firstName\":\"Lena\",\"lastName\":\"Santos\",\"middleName\":\"Reyes\",\"phone\":\"0917\",\"positionTitle\":\"Consultant\","
                + "\"hiredAt\":\"2024-02-01\",\"employmentStatus\":\"ON_LEAVE\",\"departmentId\":%s,\"roleId\":%d%s}";
        String doctor = ",\"doctor\":{\"specialty\":\"Cardiology\",\"licenseNo\":\"L-1\"}";
        String department = departmentRepository.findById(departmentId()).orElseThrow().getName();

        call(nurse, HttpMethod.PUT, own, save.formatted(departmentId(), roleId("NURSE"), ""), 403);
        String saved = call(admin, HttpMethod.PUT, own, save.formatted(departmentId(), roleId("DOCTOR"), doctor), 200);
        assertEquals("Lena R. Santos", read(saved, "$.displayName"));
        assertEquals("Consultant", read(saved, "$.positionTitle"));
        assertEquals("2024-02-01", read(saved, "$.hiredAt"));
        assertEquals("ON_LEAVE", read(saved, "$.employmentStatus"));
        assertEquals(department, read(saved, "$.department"));
        assertEquals("DOCTOR", read(saved, "$.roleName"));
        assertEquals("L-1", read(saved, "$.doctor.licenseNo"));
        int profile = read(saved, "$.doctor.id");

        // The doctor profile is kept but switched off, and comes back with the role.
        String asNurse = call(admin, HttpMethod.PUT, own, save.formatted("null", roleId("NURSE"), ""), 200);
        assertFalse((boolean) read(asNurse, "$.doctor.active"));
        assertEquals(department, read(asNurse, "$.department"));
        call(admin, HttpMethod.PUT, own, save.formatted("null", roleId("NURSE"), ",\"nurse\":{\"licenseNo\":\"N-1\"}"), 200);
        String back = call(admin, HttpMethod.PUT, own, save.formatted("null", roleId("DOCTOR"), doctor.replace("L-1", "L-2")), 200);
        assertEquals(profile, (int) read(back, "$.doctor.id"));
        assertTrue((boolean) read(back, "$.doctor.active"));
        assertEquals("L-2", read(back, "$.doctor.licenseNo"));
        call(admin, HttpMethod.PUT, own, save.formatted("null", roleId("DOCTOR"), ",\"doctor\":{\"specialty\":\"\",\"licenseNo\":\"\"}"), 400);
    }

    @Test
    void resettingAPasswordSetsTheDefaultOneAndIsAudited() throws Exception {
        String url = USERS + "/" + nurse.getId() + "/reset-password";
        call(nurse, HttpMethod.POST, url, null, 403);
        call(admin, HttpMethod.POST, url, null, 204);
        assertTrue(passwordEncoder.matches(defaultPassword, userRepository.findById(nurse.getId()).orElseThrow().getPasswordHash()));
        assertTrue(userRepository.findById(nurse.getId()).orElseThrow().getMustChangePassword());
        var rows = auditLogRepository.findAll().stream().filter(row -> "RESET_PASSWORD".equals(row.getAction())
                && nurse.getId().equals(row.getEntityId())).toList();
        assertEquals(1, rows.size());
        assertFalse((rows.getFirst().getDescription() + rows.getFirst().getNewValues()).contains(defaultPassword));
    }

    @Test
    void anAdminCannotTouchASuperAdminOrTheirOwnRole() throws Exception {
        String superUrl = USERS + "/" + superAdmin.getId();
        String superEmployee = EMPLOYEES + "/" + superAdmin.getEmployee().getId();
        call(admin, HttpMethod.GET, superUrl, null, 200);
        call(admin, HttpMethod.PATCH, superUrl + "/status", "{\"active\":false}", 403);
        call(admin, HttpMethod.POST, superUrl + "/reset-password", null, 403);
        call(admin, HttpMethod.PATCH, superEmployee + "/role", role("ADMIN"), 403);
        call(admin, HttpMethod.PUT, superEmployee, "{\"firstName\":\"A\",\"lastName\":\"B\"}", 403);
        call(admin, HttpMethod.PATCH, EMPLOYEES + "/" + nurse.getEmployee().getId() + "/role", role("SUPER_ADMIN"), 403);
        call(admin, HttpMethod.PATCH, EMPLOYEES + "/" + admin.getEmployee().getId() + "/role", role("FRONT_DESK"), 409);
        call(admin, HttpMethod.PATCH, USERS + "/" + admin.getId() + "/status", "{\"active\":false}", 409);
        call(admin, HttpMethod.POST, USERS + "/" + admin.getId() + "/reset-password", null, 409);
        call(superAdmin, HttpMethod.PATCH, superUrl + "/status", "{\"active\":false}", 409);
        call(nurse, HttpMethod.GET, USERS, null, 403);
        call(nurse, HttpMethod.GET, EMPLOYEES, null, 403);
        call(nurse, HttpMethod.GET, USERS + "/role-options", null, 403);
        call(admin, HttpMethod.GET, USERS + "/999999999", null, 404);
        call(admin, HttpMethod.PUT, ROLES + "/" + roleId("NO_ROLE") + "/permissions", "{\"permissions\":[]}", 400);
    }

    @Test
    void rolesListEveryModuleAndAChangeAppliesToTheNextRequest() throws Exception {
        call(nurse, HttpMethod.GET, ROLES, null, 403);
        String roles = call(admin, HttpMethod.GET, ROLES, null, 200);
        assertEquals(7, this.<List<Object>>read(roles, "$").size());
        assertEquals(List.of(23), this.<List<Integer>>read(roles, "$[?(@.name=='NURSE')].permissions.length()"));

        call(nurse, HttpMethod.GET, AUDIT, null, 403);
        String body = "{\"permissions\":[{\"module\":\"AUDIT_LOGS\",\"enabled\":true,\"actions\":{\"VIEW\":true}}]}";
        call(nurse, HttpMethod.PUT, ROLES + "/" + roleId("NURSE") + "/permissions", body, 403);
        call(admin, HttpMethod.PUT, ROLES + "/" + roleId("NURSE") + "/permissions", body, 200);
        call(nurse, HttpMethod.GET, AUDIT, null, 200);
    }

    @Test
    void employeesHaveTheirOwnPermissionsAndChangingARoleNeedsManage() throws Exception {
        String permissions = ROLES + "/" + roleId("SUPERVISOR") + "/permissions";
        String body = "{\"permissions\":[{\"module\":\"EMPLOYEES\",\"enabled\":true,\"actions\":{\"WRITE\":true,\"MANAGE\":%s}}]}";
        User supervisor = createUser("SUPERVISOR");
        String employee = EMPLOYEES + "/" + nurse.getEmployee().getId();
        call(supervisor, HttpMethod.GET, EMPLOYEES, null, 403);
        call(admin, HttpMethod.PUT, permissions, body.formatted("false"), 200);
        call(supervisor, HttpMethod.GET, EMPLOYEES, null, 200);
        call(supervisor, HttpMethod.GET, USERS + "/role-options", null, 200);
        call(supervisor, HttpMethod.GET, "/api/departments", null, 200);
        call(supervisor, HttpMethod.GET, USERS, null, 403);
        call(supervisor, HttpMethod.PUT, employee, "{\"firstName\":\"Lena\",\"lastName\":\"Cruz\"}", 200);
        call(supervisor, HttpMethod.PATCH, employee + "/role", role("FRONT_DESK"), 403);
        call(supervisor, HttpMethod.PUT, employee, "{\"firstName\":\"Lena\",\"lastName\":\"Cruz\",\"roleId\":%d}".formatted(roleId("ADMIN")), 403);
        call(admin, HttpMethod.PUT, permissions, body.formatted("true"), 200);
        call(supervisor, HttpMethod.PATCH, employee + "/role", role("FRONT_DESK"), 200);
    }

    @Test
    void auditLogsAreFilteredAndNewestFirst() throws Exception {
        call(admin, HttpMethod.PATCH, USERS + "/" + nurse.getId() + "/status", "{\"active\":false}", 200);
        call(admin, HttpMethod.PATCH, USERS + "/" + nurse.getId() + "/status", "{\"active\":true}", 200);
        String mine = AUDIT + "?q=" + admin.getEmail().toUpperCase();
        String rows = call(admin, HttpMethod.GET, mine + "&module=USER_ACCOUNTS&status=SUCCESS&from=" + LocalDate.now()
                + "&to=" + LocalDate.now(), null, 200);
        assertEquals(List.of("ACTIVATE_USER", "DEACTIVATE_USER"), read(rows, "$.items[*].action"));
        assertEquals(true, read(rows, "$.items[0].newValues.active"));
        assertEquals(0, (int) read(call(admin, HttpMethod.GET, mine + "&to=2020-01-01", null, 200), "$.totalItems"));
        assertEquals(0, (int) read(call(admin, HttpMethod.GET, mine + "&status=DENIED", null, 200), "$.totalItems"));
        assertTrue(this.<List<String>>read(call(admin, HttpMethod.GET, AUDIT + "/modules", null, 200), "$").contains("USER_ACCOUNTS"));
    }

    @Test
    void theDashboardLeavesOutWhatTheRoleMayNotView() throws Exception {
        String all = call(superAdmin, HttpMethod.GET, "/api/dashboard", null, 200);
        for (String total : List.of("inpatients", "occupiedBeds", "totalBeds", "appointmentsToday", "openAdmissionRequests", "openPatientAlerts")) {
            assertNotNull(read(all, "$." + total), total);
        }
        String own = call(nurse, HttpMethod.GET, "/api/dashboard", null, 200);
        assertNotNull(read(own, "$.inpatients"));
        assertNull(read(own, "$.appointmentsToday"));
        assertNull(read(own, "$.openAdmissionRequests"));
        String desk = call(createUser("FRONT_DESK"), HttpMethod.GET, "/api/dashboard", null, 200);
        assertNotNull(read(desk, "$.appointmentsToday"));
        assertNull(read(desk, "$.inpatients"));
        assertNull(read(desk, "$.totalBeds"));
        assertNull(read(desk, "$.openPatientAlerts"));
    }

    private String newUser(String email) {
        return "{\"firstName\":\"Lena\",\"lastName\":\"Cruz\",\"email\":\"%s\"}".formatted(email);
    }

    private String role(String name) {
        return "{\"roleId\":%d}".formatted(roleId(name));
    }

    private String doctorProfile(User account) {
        return "/api/doctors/" + account.getEmployee().getId() + "/profile";
    }

    private long departmentId() {
        return departmentRepository.findAll().getFirst().getId();
    }

    private long roleId(String name) {
        return roleRepository.findByName(name).orElseThrow().getId();
    }

    private User createUser(String role) {
        Employee employee = employeeRepository.save(Employee.builder().firstName(role).lastName("Tester")
                .employmentStatus("ACTIVE").build());
        return userRepository.save(User.builder().email(UUID.randomUUID() + "@test.local").passwordHash("x")
                .employee(employee).role(roleRepository.findByName(role).orElseThrow()).build());
    }

    private String call(User as, HttpMethod method, String url, String body, int expected) throws Exception {
        var call = request(method, url).with(user(UserPrincipal.fromUser(as))).with(csrf());
        if (body != null) {
            call.contentType(MediaType.APPLICATION_JSON).content(body);
        }
        var response = mockMvc.perform(call).andReturn().getResponse();
        assertEquals(expected, response.getStatus(), method + " " + url + ": " + response.getContentAsString());
        return response.getContentAsString();
    }

    private static long id(String json) {
        return ((Number) JsonPath.read(json, "$.id")).longValue();
    }

    private <T> T read(String json, String path) {
        return JsonPath.read(json, path);
    }
}
