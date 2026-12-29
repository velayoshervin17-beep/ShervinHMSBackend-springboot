package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.EmployeeRole;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.RolePermission;
import com.shervin_hms_project.hms.entity.RolePermissionAction;
import com.shervin_hms_project.hms.entity.SeedHistory;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.EmployeeRoleRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.SeedHistoryRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.CommandLineRunner;
import org.springframework.core.annotation.Order;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Creates the super admin role and the first super admin. It runs once per database: after that, the SUPER_ADMIN row in
 * seed_history makes every later start skip it, so changes made to the account are kept.
 */
@Component
@Order(1)
@RequiredArgsConstructor
public class SuperAdminSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SuperAdminSeeder.class);
    private static final String SEEDER = "SUPER_ADMIN";

    private final SeedHistoryRepository seedHistoryRepository;
    private final RoleRepository roleRepository;
    private final UserRepository userRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeRoleRepository employeeRoleRepository;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.seed.enabled:true}")
    private boolean seedEnabled;

    @Value("${app.seed.super-admin.email:superadmin@hms.local}")
    private String superAdminEmail;

    @Value("${app.seed.super-admin.password:ChangeMe@123}")
    private String superAdminPassword;

    @Value("${app.seed.super-admin.employee-no:EMP-SA-001}")
    private String superAdminEmployeeNo;

    @Value("${app.seed.super-admin.first-name:System}")
    private String superAdminFirstName;

    @Value("${app.seed.super-admin.last-name:Admin}")
    private String superAdminLastName;

    @Value("${app.seed.super-admin.middle-name:}")
    private String superAdminMiddleName;

    @Value("${app.seed.super-admin.middle-initial:}")
    private String superAdminMiddleInitial;

    @Value("${app.seed.super-admin.suffix:}")
    private String superAdminSuffix;

    @Override
    @Transactional
    public void run(String... args) {
        if (!seedEnabled) {
            log.info("Superadmin seeding disabled (app.seed.enabled=false)");
            return;
        }

        if (seedHistoryRepository.existsById(SEEDER)) {
            log.info("Super admin was already added, skipping");
            return;
        }

        Role superAdminRole = seedSuperAdminRole();
        Employee superAdminEmployee = seedSuperAdminUser(superAdminRole);
        seedEmployeeRole(superAdminEmployee, superAdminRole);
        seedHistoryRepository.save(new SeedHistory(SEEDER));
    }

    private Role seedSuperAdminRole() {
        Role role = roleRepository.findByName(RbacCatalog.ROLE_SUPER_ADMIN)
                .orElseGet(() -> Role.builder()
                        .name(RbacCatalog.ROLE_SUPER_ADMIN)
                        .description("Full system access")
                        .permissions(new ArrayList<>())
                        .build());

        role.setName(RbacCatalog.ROLE_SUPER_ADMIN);
        role.setDescription("Full system access");

        if (role.getPermissions() == null) {
            role.setPermissions(new ArrayList<>());
        }

        Map<String, RolePermission> existingByModule = new LinkedHashMap<>();
        for (RolePermission permission : role.getPermissions()) {
            existingByModule.put(permission.getModule(), permission);
        }

        List<RolePermission> desiredPermissions = new ArrayList<>();
        for (RbacCatalog.ModuleDef module : RbacCatalog.MODULES) {
            RolePermission permission = existingByModule.getOrDefault(module.code(),
                    RolePermission.builder()
                            .role(role)
                            .module(module.code())
                            .actions(new ArrayList<>())
                            .build());

            permission.setRole(role);
            permission.setModule(module.code());
            permission.setEnabled(true);

            if (permission.getActions() == null) {
                permission.setActions(new ArrayList<>());
            }

            Map<String, RolePermissionAction> existingActions = new LinkedHashMap<>();
            for (RolePermissionAction action : permission.getActions()) {
                existingActions.put(action.getAction(), action);
            }

            List<RolePermissionAction> desiredActions = new ArrayList<>();
            for (String actionCode : RbacCatalog.ACTIONS) {
                RolePermissionAction action = existingActions.getOrDefault(actionCode,
                        RolePermissionAction.builder()
                                .rolePermission(permission)
                                .action(actionCode)
                                .build());
                action.setRolePermission(permission);
                action.setAction(actionCode);
                action.setAllowed(true);
                desiredActions.add(action);
            }

            permission.getActions().clear();
            permission.getActions().addAll(desiredActions);
            desiredPermissions.add(permission);
        }

        role.getPermissions().clear();
        role.getPermissions().addAll(desiredPermissions);

        Role saved = roleRepository.save(role);
        log.info("Seeded role {} with {} modules", saved.getName(), saved.getPermissions().size());
        return saved;
    }

    private Employee seedSuperAdminUser(Role superAdminRole) {
        String email = normalizeEmail(superAdminEmail);
        if (email == null || email.isBlank()) {
            throw new IllegalStateException("app.seed.super-admin.email must not be blank");
        }
        if (superAdminPassword == null || superAdminPassword.isBlank()) {
            throw new IllegalStateException("app.seed.super-admin.password must not be blank");
        }

        Employee employee = findSeedEmployee(email).orElseGet(Employee::new);
        employee.setEmployeeNo(blankToNull(superAdminEmployeeNo));
        employee.setFirstName(superAdminFirstName);
        employee.setLastName(superAdminLastName);
        employee.setMiddleName(blankToNull(superAdminMiddleName));
        employee.setMiddleInitial(blankToNull(superAdminMiddleInitial));
        employee.setSuffix(blankToNull(superAdminSuffix));
        employee.setEmail(email);
        if (employee.getEmploymentStatus() == null || employee.getEmploymentStatus().isBlank()) {
            employee.setEmploymentStatus("ACTIVE");
        }
        Employee savedEmployee = employeeRepository.save(employee);

        User user = userRepository.findByEmail(email).orElseGet(User::new);
        boolean isNew = user.getId() == null;
        user.setEmail(email);
        user.setEmployee(savedEmployee);
        user.setRole(superAdminRole);
        user.setIsActive(true);
        if (isNew || user.getPasswordHash() == null || user.getPasswordHash().isBlank()) {
            user.setPasswordHash(passwordEncoder.encode(superAdminPassword));
        }
        userRepository.save(user);

        log.info("Seeded superadmin user {} (role={})", email, superAdminRole.getName());
        return savedEmployee;
    }

    private void seedEmployeeRole(Employee employee, Role role) {
        EmployeeRole employeeRole = employeeRoleRepository.findByEmployeeId(employee.getId())
                .orElseGet(() -> EmployeeRole.builder().employee(employee).build());
        employeeRole.setRole(role);
        employeeRoleRepository.save(employeeRole);
    }

    private Optional<Employee> findSeedEmployee(String email) {
        Optional<User> existingUser = userRepository.findByEmail(email);
        if (existingUser.isPresent() && existingUser.get().getEmployee() != null) {
            return Optional.of(existingUser.get().getEmployee());
        }
        if (superAdminEmployeeNo != null && !superAdminEmployeeNo.isBlank()) {
            return employeeRepository.findAll().stream()
                    .filter(e -> superAdminEmployeeNo.equals(e.getEmployeeNo()))
                    .findFirst();
        }
        return Optional.empty();
    }

    private String normalizeEmail(String email) {
        return email == null ? null : email.trim().toLowerCase();
    }

    private String blankToNull(String value) {
        if (value == null) return null;
        String trimmed = value.trim();
        return trimmed.isEmpty() ? null : trimmed;
    }
}
