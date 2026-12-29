package com.shervin_hms_project.hms.service.admin;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.admin.CreateUserRequest;
import com.shervin_hms_project.hms.dto.admin.RoleOption;
import com.shervin_hms_project.hms.dto.admin.UserResponse;
import com.shervin_hms_project.hms.dto.auth.RegisterRequest;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.staff.CreateEmployeeRequest;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.AuthService;
import com.shervin_hms_project.hms.service.staff.EmployeeService;
import com.shervin_hms_project.hms.service.staff.StaffProfileService;
import com.shervin_hms_project.hms.service.document.EmployeePhotos;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.StaffRoleCatalog;
import com.shervin_hms_project.hms.util.TextValues;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Join;
import jakarta.persistence.criteria.JoinType;
import jakarta.persistence.criteria.Predicate;
import lombok.RequiredArgsConstructor;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;

import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class UserAccountService {

    private static final int MAX_PAGE_SIZE = 200;

    private final UserRepository userRepository;
    private final RoleRepository roleRepository;
    private final EmployeeRepository employeeRepository;
    private final EmployeeService employeeService;
    private final StaffProfileService staffProfileService;
    private final AuthService authService;
    private final CurrentUserService currentUserService;
    private final RbacPermissionEvaluator rbac;
    private final AuditService auditService;
    private final EmployeePhotos employeePhotos;
    private final PasswordEncoder passwordEncoder;

    @Value("${app.accounts.default-password}")
    private String defaultPassword;

    @Transactional(readOnly = true)
    public PageResponse<UserResponse> search(String q, Long roleId, Boolean active, int page, int size) {
        String text = TextValues.trimToNull(q);
        Specification<User> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (text != null) {
                String pattern = "%" + text.toLowerCase(Locale.ROOT) + "%";
                Join<User, Employee> employee = root.join("employee", JoinType.LEFT);
                Expression<String> name = cb.concat(cb.concat(employee.get("firstName"), " "), employee.get("lastName"));
                all.add(cb.or(cb.like(cb.lower(root.get("email")), pattern), cb.like(cb.lower(name), pattern)));
            }
            if (roleId != null) {
                all.add(cb.equal(root.get("role").get("id"), roleId));
            }
            if (active != null) {
                all.add(cb.equal(root.get("isActive"), active));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        Page<User> found = userRepository.findAll(matching, PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("email")));
        Map<Long, String> photos = employeePhotos.urls(found.stream().map(UserAccountService::employeeId)
                .filter(Objects::nonNull).toList());
        return PageResponse.of(found, user -> toResponse(user, photos.get(employeeId(user))));
    }

    @Transactional(readOnly = true)
    public List<RoleOption> getRoleOptions() {
        return roleRepository.findAll(Sort.by("id")).stream()
                .map(role -> new RoleOption(role.getId(), role.getName(), role.getDescription()))
                .toList();
    }

    @Transactional(readOnly = true)
    public UserResponse get(Long userId) {
        return toResponse(findUser(userId));
    }

    /** The person is added to Employees at the same time, where their role is chosen. */
    @Transactional
    public UserResponse create(CreateUserRequest request) {
        String email = request.email().trim().toLowerCase(Locale.ROOT);
        if (userRepository.existsByEmail(email) || employeeRepository.existsByEmail(email)) {
            throw new HmsDomainException(CONFLICT, "Another account or staff record already has this email");
        }
        Role noRole = roleRepository.findByName(StaffRoleCatalog.NO_ROLE).orElseThrow();
        Long employeeId = employeeService.createEmployee(new CreateEmployeeRequest(
                null, request.firstName().trim(), request.lastName().trim(), TextValues.trimToNull(request.middleName()),
                null, TextValues.trimToNull(request.suffix()), email, null, null, null, null, "ACTIVE", noRole.getId())).id();
        RegisterRequest account = new RegisterRequest();
        account.setEmail(email);
        account.setPassword(defaultPassword);
        account.setRoleId(noRole.getId());
        account.setEmployeeId(employeeId);
        User user = findUser(authService.register(account).userId());
        user.setMustChangePassword(true);
        return toResponse(user);
    }

    @Transactional
    public void resetPassword(Long userId) {
        User user = findChangeable(userId);
        if (isSelf(user)) {
            throw new HmsDomainException(CONFLICT, "You cannot reset your own password");
        }
        user.setPasswordHash(passwordEncoder.encode(defaultPassword));
        user.setMustChangePassword(true);
        userRepository.save(user);
        audit("RESET_PASSWORD", "Reset the password of " + user.getEmail(), user, null, null);
    }

    @Transactional
    public UserResponse changeStatus(Long userId, boolean active) {
        User user = findChangeable(userId);
        if (isSelf(user)) {
            throw new HmsDomainException(CONFLICT, "You cannot deactivate your own account");
        }
        Map<String, Object> oldValues = snapshot(user);
        user.setIsActive(active);
        userRepository.saveAndFlush(user);
        if (user.getEmployee() != null) {
            staffProfileService.syncActive(user.getEmployee().getId(), user.getRole(), active);
        }
        audit(active ? "ACTIVATE_USER" : "DEACTIVATE_USER",
                (active ? "Activated" : "Deactivated") + " user account " + user.getEmail(), user,
                oldValues, snapshot(user));
        return toResponse(user);
    }

    private User findUser(Long userId) {
        return userRepository.findById(userId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "User not found"));
    }

    private User findChangeable(Long userId) {
        User user = findUser(userId);
        if (isSuperAdmin(user) && !rbac.isSuperAdmin()) {
            throw new HmsDomainException(FORBIDDEN, "Only a super admin can change a super admin's account");
        }
        return user;
    }

    private boolean isSelf(User user) {
        return user.getId().equals(currentUserService.requireUser().getId());
    }

    private boolean isSuperAdmin(User user) {
        return StaffRoleCatalog.SUPER_ADMIN.equalsIgnoreCase(user.getRole().getName());
    }

    private Map<String, Object> snapshot(User user) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("email", user.getEmail());
        values.put("name", PersonNames.of(user));
        values.put("role", user.getRole().getName());
        values.put("active", user.getIsActive());
        return values;
    }

    private void audit(String action, String description, User user, Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module("USER_ACCOUNTS")
                .action(action)
                .entityType("USER")
                .entityId(user.getId())
                .description(description)
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }

    private static Long employeeId(User user) {
        return user.getEmployee() == null ? null : user.getEmployee().getId();
    }

    private UserResponse toResponse(User user) {
        return toResponse(user, employeePhotos.url(employeeId(user)));
    }

    private UserResponse toResponse(User user, String photoUrl) {
        return new UserResponse(user.getId(), user.getEmail(), PersonNames.of(user), user.getRole().getId(),
                user.getRole().getName(), Boolean.TRUE.equals(user.getIsActive()), user.getLastLoginAt(), user.getCreatedAt(), photoUrl);
    }
}
