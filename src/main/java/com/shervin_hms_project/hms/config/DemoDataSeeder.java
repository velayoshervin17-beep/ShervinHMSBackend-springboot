package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.dto.admin.CreateUserRequest;
import com.shervin_hms_project.hms.dto.admission.AssignNurseRequest;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequest;
import com.shervin_hms_project.hms.dto.admission.CreateAdmissionRequestRequest;
import com.shervin_hms_project.hms.dto.inpatient.RecordVitalSignRequest;
import com.shervin_hms_project.hms.dto.inpatient.ReportPatientAlertRequest;
import com.shervin_hms_project.hms.dto.nursing.NurseScheduleRequest;
import com.shervin_hms_project.hms.dto.patient.RegisterPatientRequest;
import com.shervin_hms_project.hms.dto.scheduling.BookAppointmentRequest;
import com.shervin_hms_project.hms.dto.scheduling.CreatePhysicianScheduleRequest;
import com.shervin_hms_project.hms.dto.staff.CreateDoctorProfileRequest;
import com.shervin_hms_project.hms.dto.staff.CreateNurseProfileRequest;
import com.shervin_hms_project.hms.dto.staff.EmployeeResponse;
import com.shervin_hms_project.hms.dto.ward.SaveBedRequest;
import com.shervin_hms_project.hms.dto.ward.SaveRoomRequest;
import com.shervin_hms_project.hms.dto.ward.SaveWardRequest;
import com.shervin_hms_project.hms.dto.ward.WardBedsResponse;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.SeedHistory;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.AdmissionType;
import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentType;
import com.shervin_hms_project.hms.enums.LevelOfCare;
import com.shervin_hms_project.hms.enums.PatientAlertCategory;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.SeedHistoryRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.UserPrincipal;
import com.shervin_hms_project.hms.service.admin.UserAccountService;
import com.shervin_hms_project.hms.service.admission.AdmissionRequestService;
import com.shervin_hms_project.hms.service.admission.AdmissionService;
import com.shervin_hms_project.hms.service.admission.NurseAssignmentService;
import com.shervin_hms_project.hms.service.inpatient.PatientAlertService;
import com.shervin_hms_project.hms.service.inpatient.VitalSignService;
import com.shervin_hms_project.hms.service.nursing.NurseScheduleService;
import com.shervin_hms_project.hms.service.patient.PatientService;
import com.shervin_hms_project.hms.service.scheduling.AppointmentService;
import com.shervin_hms_project.hms.service.scheduling.PhysicianScheduleService;
import com.shervin_hms_project.hms.service.staff.EmployeeService;
import com.shervin_hms_project.hms.service.staff.StaffProfileService;
import com.shervin_hms_project.hms.service.ward.WardService;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.security.authentication.UsernamePasswordAuthenticationToken;
import org.springframework.security.core.context.SecurityContextHolder;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.math.BigDecimal;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Test accounts and sample records for local development. Off unless APP_SEED_DEMO_ENABLED=true, and refused on a
 * database that is not on this computer. The super admin account comes from {@link SuperAdminSeeder}.
 *
 * <p>Records are saved through the same services as the screens, signed in as the super admin, so the hospital rules
 * apply. Everything is saved together or not at all. It runs once per database: after that, the DEMO_DATA row in
 * seed_history makes every later start skip it, even when sample records were changed or removed.</p>
 */
@Component
@Order(2)
@ConditionalOnProperty(name = "app.seed.demo.enabled", havingValue = "true")
@RequiredArgsConstructor
public class DemoDataSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(DemoDataSeeder.class);
    private static final String SEEDER = "DEMO_DATA";
    private static final String LOCAL_DATABASE = "jdbc:postgresql://(localhost|127\\.0\\.0\\.1|\\[::1])[:/].*";

    private final SeedHistoryRepository seedHistoryRepository;
    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserAccountService userAccountService;
    private final EmployeeService employeeService;
    private final StaffProfileService staffProfileService;
    private final PasswordEncoder passwordEncoder;
    private final WardService wardService;
    private final PatientService patientService;
    private final PhysicianScheduleService scheduleService;
    private final AppointmentService appointmentService;
    private final AdmissionRequestService admissionRequestService;
    private final AdmissionService admissionService;
    private final NurseAssignmentService nurseAssignmentService;
    private final NurseScheduleService nurseScheduleService;
    private final VitalSignService vitalSignService;
    private final PatientAlertService patientAlertService;
    private final TransactionTemplate transaction;

    static final Set<String> CLINIC_DAYS = Set.of("MON", "WED", "FRI");

    @Value("${spring.datasource.url}")
    private String databaseUrl;

    @Value("${app.seed.demo.password:}")
    private String password;

    @Override
    public void run(String... args) {
        if (seedHistoryRepository.existsById(SEEDER)) {
            log.info("Test data was already added, skipping");
            return;
        }
        requireLocalDatabase(databaseUrl);
        if (password.length() < 8) {
            throw new IllegalStateException("Set APP_SEED_DEMO_PASSWORD to at least 8 characters, or turn off APP_SEED_DEMO_ENABLED");
        }
        try {
            transaction.executeWithoutResult(status -> {
                signInAsSuperAdmin();
                seed();
                seedHistoryRepository.save(new SeedHistory(SEEDER));
            });
        } finally {
            SecurityContextHolder.clearContext();
        }
    }

    static void requireLocalDatabase(String databaseUrl) {
        if (!databaseUrl.matches(LOCAL_DATABASE)) {
            throw new IllegalStateException("APP_SEED_DEMO_ENABLED is for a database on this computer only. Turn it off");
        }
    }

    private void signInAsSuperAdmin() {
        User superAdmin = userRepository.findByRole_NameIgnoreCaseAndIsActiveTrue(RbacCatalog.ROLE_SUPER_ADMIN).stream()
                .findFirst()
                .orElseThrow(() -> new IllegalStateException("Test data needs a super admin. Set APP_SEED_ENABLED=true"));
        UserPrincipal principal = UserPrincipal.fromUser(superAdmin);
        SecurityContextHolder.getContext().setAuthentication(
                new UsernamePasswordAuthenticationToken(principal, null, principal.getAuthorities()));
    }

    private void seed() {
        Department medicine = departmentRepository.findByCode("MED").orElseThrow();
        createUser("admin", "ADMIN", "Alma", "Santos", null, null, null);
        createUser("admission", "ADMISSION", "Ben", "Garcia", null, null, null);
        EmployeeResponse doctor = createUser("doctor", "DOCTOR", "Diego", "Reyes", medicine,
                new CreateDoctorProfileRequest("Internal Medicine", "TEST-DOC-1", null, "101"), null);
        createUser("supervisor", "SUPERVISOR", "Sofia", "Mendoza", null, null, null);
        EmployeeResponse nurse = createUser("nurse", "NURSE", "Nina", "Cruz", medicine, null,
                new CreateNurseProfileRequest("TEST-NUR-1"));
        EmployeeResponse secondNurse = createUser("nurse2", "NURSE", "Carla", "Santos", medicine, null,
                new CreateNurseProfileRequest("TEST-NUR-2"));
        createUser("frontdesk", "FRONT_DESK", "Felix", "Ramos", null, null, null);
        if (doctor != null && nurse != null && secondNurse != null) {
            seedRecords(medicine.getId(), doctor.doctor().id(), nurse.nurse().id(), secondNurse.nurse().id());
        }
        log.info("Test data is ready");
    }

    /** Returns null when the account already exists. */
    private EmployeeResponse createUser(String name, String role, String firstName, String lastName, Department department,
                                    CreateDoctorProfileRequest doctor, CreateNurseProfileRequest nurse) {
        String email = name + "@hms.local";
        if (userRepository.existsByEmail(email)) {
            return null;
        }
        User user = userRepository.findById(userAccountService.create(
                new CreateUserRequest(firstName, lastName, null, null, email)).id()).orElseThrow();
        user.setPasswordHash(passwordEncoder.encode(password));
        user.setMustChangePassword(false);
        long employeeId = user.getEmployee().getId();
        user.getEmployee().setDepartment(department);
        employeeService.changeRole(employeeId, roleRepository.findByName(role).orElseThrow().getId());
        if (doctor != null) {
            staffProfileService.createDoctorProfile(employeeId, doctor);
        }
        if (nurse != null) {
            staffProfileService.createNurseProfile(employeeId, nurse);
        }
        return employeeService.getEmployee(employeeId);
    }

    private void seedRecords(long departmentId, long doctorId, long nurseId, long secondNurseId) {
        WardBedsResponse general = createWard("Sample General Ward", "2nd floor", "General", "201", "202");
        WardBedsResponse intensive = createWard("Sample ICU", "3rd floor", "Intensive care", "301");

        long ana = registerPatient("Ana", "Dela Cruz", LocalDate.of(1984, 3, 12), Sex.FEMALE, "09170000001");
        long marco = registerPatient("Marco", "Villanueva", LocalDate.of(1957, 11, 2), Sex.MALE, "09170000002");
        long liza = registerPatient("Liza", "Bautista", LocalDate.of(1996, 7, 25), Sex.FEMALE, "09170000003");
        long paolo = registerPatient("Paolo", "Aquino", LocalDate.of(1971, 1, 30), Sex.MALE, "09170000004");

        long first = admit(ana, general, doctorId, departmentId, AdmissionType.ELECTIVE, "Observation after a fever");
        admit(marco, intensive, doctorId, departmentId, AdmissionType.EMERGENCY, "Close monitoring");
        // Carla also works on weekends, so leave and cover can be tried with two nurses.
        nurseScheduleService.saveSchedule(nurseId, new NurseScheduleRequest(general.ward().id(), LocalDate.now(),
                Map.of("MON", "AM", "TUE", "AM", "WED", "AM", "THU", "AM", "FRI", "AM")));
        nurseScheduleService.saveSchedule(secondNurseId, new NurseScheduleRequest(general.ward().id(), LocalDate.now(),
                Map.of("TUE", "AM", "WED", "AM", "THU", "PM", "FRI", "PM", "SAT", "AM", "SUN", "AM")));
        nurseAssignmentService.assign(first, new AssignNurseRequest(nurseId, "AM", null));
        vitalSignService.record(first, new RecordVitalSignRequest(118, 76, 82, 18, new BigDecimal("37.2"), 98, 2, null, null));
        patientAlertService.report(first, new ReportPatientAlertRequest(PatientAlertCategory.CHANGE_IN_CONDITION,
                "Patient reports dizziness when standing", null, null, "Helped back to bed", null, false));
        admissionRequestService.create(new CreateAdmissionRequestRequest(liza, doctorId, departmentId,
                "Needs inpatient care", AdmissionPriority.HIGH, null, general.ward().id(), LevelOfCare.GENERAL, null));

        // Three clinic days, so booking can be tried on days with and without a clinic.
        scheduleService.createSchedule(doctorId, new CreatePhysicianScheduleRequest(
                CLINIC_DAYS, LocalTime.of(7, 0), LocalTime.of(23, 30), 30, "101", true));
        LocalDate today = LocalDate.now();
        appointmentService.getAvailableSlots(doctorId, today).stream().findFirst()
                .ifPresent(slot -> book(paolo, doctorId, today, slot.time(), AppointmentSource.FRONT_DESK));
        LocalDate nextClinic = today.plusDays(1);
        while (!CLINIC_DAYS.contains(nextClinic.getDayOfWeek().name().substring(0, 3))) {
            nextClinic = nextClinic.plusDays(1);
        }
        book(liza, doctorId, nextClinic, LocalTime.of(9, 0), AppointmentSource.ONLINE);
    }

    private WardBedsResponse createWard(String name, String floor, String type, String... rooms) {
        long wardId = wardService.saveWard(null, new SaveWardRequest(name, floor, type, true)).ward().id();
        for (String number : rooms) {
            WardBedsResponse saved = wardService.saveRoom(null, new SaveRoomRequest(wardId, number, "Semi-private", true));
            long roomId = saved.rooms().stream().filter(room -> room.number().equals(number)).findFirst().orElseThrow().id();
            for (String bed : List.of("A", "B")) {
                wardService.saveBed(null, new SaveBedRequest(roomId, bed));
            }
        }
        return wardService.getBeds(wardId);
    }

    private long registerPatient(String firstName, String lastName, LocalDate dateOfBirth, Sex sex, String phone) {
        return patientService.register(new RegisterPatientRequest(firstName, lastName, null, null, null, dateOfBirth, sex,
                phone, "Sample address", null, null, null)).id();
    }

    private long admit(long patientId, WardBedsResponse ward, long doctorId, long departmentId, AdmissionType type, String reason) {
        long bedId = ward.rooms().getFirst().beds().getFirst().id();
        return admissionService.create(new CreateAdmissionRequest(patientId, null, doctorId, bedId, ward.ward().id(),
                departmentId, type, reason, null, null)).id();
    }

    private void book(long patientId, long doctorId, LocalDate date, LocalTime time, AppointmentSource source) {
        appointmentService.bookAppointment(new BookAppointmentRequest(patientId, null, null, null, doctorId, date, time,
                AppointmentType.CONSULTATION, "Check-up", source));
    }
}
