package com.shervin_hms_project.hms.service;

import com.shervin_hms_project.hms.security.SessionCookie;
import jakarta.servlet.http.Cookie;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.JwtService;
import com.shervin_hms_project.hms.security.UserPrincipal;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.boot.webmvc.test.autoconfigure.AutoConfigureMockMvc;
import org.springframework.http.HttpHeaders;
import org.springframework.http.MediaType;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.test.web.servlet.MockMvc;
import org.springframework.test.web.servlet.ResultActions;
import org.springframework.transaction.annotation.Transactional;

import java.util.UUID;

import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.get;
import static org.springframework.test.web.servlet.request.MockMvcRequestBuilders.post;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.header;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.jsonPath;
import static org.springframework.test.web.servlet.result.MockMvcResultMatchers.status;

/** Every test uses its own address, because attempts are counted per address. */
@SpringBootTest(properties = {
        "app.rate-limit.login-attempts=3",
        "app.rate-limit.auth-per-minute=8",
        "app.rate-limit.api-per-minute=5"})
@AutoConfigureMockMvc
@Transactional
class SignInSecurityIntegrationTest {

    private static final String PASSWORD = "Test-only-1";

    @Autowired private MockMvc mockMvc;
    @Autowired private UserRepository userRepository;
    @Autowired private RoleRepository roleRepository;
    @Autowired private EmployeeRepository employeeRepository;
    @Autowired private DepartmentRepository departmentRepository;
    @Autowired private DoctorProfileRepository doctorProfileRepository;
    @Autowired private PasswordEncoder passwordEncoder;
    @Autowired private JwtService jwtService;

    private User doctor;

    @BeforeEach
    void createDoctor() {
        Employee employee = employeeRepository.save(Employee.builder()
                .firstName("Andrea").lastName("Reyes").employmentStatus("ACTIVE").build());
        doctor = userRepository.save(User.builder()
                .email(UUID.randomUUID() + "@test.local").passwordHash(passwordEncoder.encode(PASSWORD))
                .employee(employee).role(roleRepository.findByName("DOCTOR").orElseThrow()).build());
    }

    @Test
    void aWrongPasswordAndAnUnknownEmailGetTheSameAnswer() throws Exception {
        login("10.0.0.1", doctor.getEmail(), "wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is incorrect"));
        login("10.0.0.1", "nobody@test.local", "wrong-password").andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Email or password is incorrect"));
    }

    @Test
    void repeatedWrongPasswordsAreBlockedOnlyForThatAddress() throws Exception {
        for (int i = 0; i < 3; i++) {
            login("10.0.0.2", doctor.getEmail(), "wrong-password").andExpect(status().isUnauthorized());
        }
        login("10.0.0.2", doctor.getEmail().toUpperCase(), PASSWORD).andExpect(status().isTooManyRequests())
                .andExpect(header().exists(HttpHeaders.RETRY_AFTER))
                .andExpect(jsonPath("$.status").value(429));
        login("10.0.0.3", doctor.getEmail(), PASSWORD).andExpect(status().isNoContent());
    }

    @Test
    void aSuccessfulSignInClearsTheCount() throws Exception {
        for (int round = 0; round < 2; round++) {
            login("10.0.0.4", doctor.getEmail(), "wrong-password").andExpect(status().isUnauthorized());
            login("10.0.0.4", doctor.getEmail(), "wrong-password").andExpect(status().isUnauthorized());
            login("10.0.0.4", doctor.getEmail(), PASSWORD).andExpect(status().isNoContent());
        }
    }

    @Test
    void oneAddressCannotTryManyEmails() throws Exception {
        for (int i = 0; i < 8; i++) {
            login("10.0.0.5", "guess" + i + "@test.local", "wrong-password").andExpect(status().isUnauthorized());
        }
        login("10.0.0.5", "guess9@test.local", "wrong-password").andExpect(status().isTooManyRequests());
    }

    @Test
    void aSignedInUserHasARequestLimit() throws Exception {
        String token = token(doctor);
        for (int i = 0; i < 5; i++) {
            me(token).andExpect(status().isOk());
        }
        me(token).andExpect(status().isTooManyRequests()).andExpect(header().exists(HttpHeaders.RETRY_AFTER));
    }

    @Test
    void meReturnsTheNameProfileAndPermissions() throws Exception {
        DoctorProfile profile = doctorProfileRepository.save(DoctorProfile.builder().employee(doctor.getEmployee()).build());
        me(token(doctor)).andExpect(status().isOk())
                .andExpect(jsonPath("$.firstName").value("Andrea"))
                .andExpect(jsonPath("$.displayName").value("Andrea Reyes"))
                .andExpect(jsonPath("$.doctorProfileId").value(profile.getId()))
                .andExpect(jsonPath("$.nurseProfileId").isEmpty())
                .andExpect(jsonPath("$.role.name").value("DOCTOR"))
                .andExpect(jsonPath("$.role.permissions[?(@.module=='PATIENTS')].actions.VIEW").value(true));
        mockMvc.perform(get("/api/me").with(from("10.0.0.6"))).andExpect(status().isUnauthorized())
                .andExpect(jsonPath("$.message").value("Sign in to continue"));
    }

    @Test
    void aDeactivatedUserLosesAccessAtOnce() throws Exception {
        String token = token(doctor);
        me(token).andExpect(status().isOk());
        doctor.setIsActive(false);
        userRepository.saveAndFlush(doctor);
        me(token).andExpect(status().isUnauthorized());
        login("10.0.0.7", doctor.getEmail(), PASSWORD).andExpect(status().isUnauthorized());
    }

    private String token(User user) {
        return jwtService.generateToken(UserPrincipal.fromUser(user));
    }

    private ResultActions me(String token) throws Exception {
        return mockMvc.perform(get("/api/me").cookie(new Cookie(SessionCookie.NAME, token)));
    }

    private ResultActions login(String address, String email, String password) throws Exception {
        return mockMvc.perform(post("/api/auth/login").with(from(address)).contentType(MediaType.APPLICATION_JSON)
                .content("{\"email\":\"%s\",\"password\":\"%s\"}".formatted(email, password)));
    }

    private static org.springframework.test.web.servlet.request.RequestPostProcessor from(String address) {
        return request -> {
            request.setRemoteAddr(address);
            return request;
        };
    }
}
