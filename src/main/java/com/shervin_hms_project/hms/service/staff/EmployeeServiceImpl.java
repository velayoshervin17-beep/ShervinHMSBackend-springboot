package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.audit.AuditLogRequest;
import com.shervin_hms_project.hms.audit.AuditService;
import com.shervin_hms_project.hms.dto.common.PageResponse;
import com.shervin_hms_project.hms.dto.staff.CreateDoctorProfileRequest;
import com.shervin_hms_project.hms.dto.staff.CreateEmployeeRequest;
import com.shervin_hms_project.hms.dto.staff.CreateNurseProfileRequest;
import com.shervin_hms_project.hms.dto.staff.EmployeeResponse;
import com.shervin_hms_project.hms.dto.staff.UpdateEmployeeRequest;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.EmployeeRole;
import com.shervin_hms_project.hms.entity.NurseProfile;
import com.shervin_hms_project.hms.entity.Role;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.EmployeeRepository;
import com.shervin_hms_project.hms.repository.EmployeeRoleRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.RoleRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import com.shervin_hms_project.hms.security.CurrentUserService;
import com.shervin_hms_project.hms.security.RbacPermissionEvaluator;
import com.shervin_hms_project.hms.service.document.EmployeePhotos;
import com.shervin_hms_project.hms.util.PersonNames;
import com.shervin_hms_project.hms.util.StaffRoleCatalog;
import com.shervin_hms_project.hms.util.TextValues;
import jakarta.persistence.criteria.Expression;
import jakarta.persistence.criteria.Predicate;
import jakarta.persistence.criteria.Root;
import jakarta.persistence.criteria.Subquery;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Sort;
import org.springframework.data.jpa.domain.Specification;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.stream.Collectors;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.CONFLICT;
import static org.springframework.http.HttpStatus.FORBIDDEN;
import static org.springframework.http.HttpStatus.NOT_FOUND;

@Service
@RequiredArgsConstructor
public class EmployeeServiceImpl implements EmployeeService {

    private static final int MAX_PAGE_SIZE = 200;

    private final EmployeeRepository employeeRepository;
    private final EmployeeRoleRepository employeeRoleRepository;
    private final RoleRepository roleRepository;
    private final DepartmentRepository departmentRepository;
    private final UserRepository userRepository;
    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final StaffProfileService staffProfileService;
    private final CurrentUserService currentUserService;
    private final RbacPermissionEvaluator rbac;
    private final AuditService auditService;
    private final EmployeePhotos employeePhotos;

    @Override
    @Transactional
    public EmployeeResponse createEmployee(CreateEmployeeRequest request) {
        String employeeNo = TextValues.trimToNull(request.employeeNo());
        if (employeeNo != null && employeeRepository.existsByEmployeeNo(employeeNo)) {
            throw new HmsDomainException(CONFLICT, "Employee number already exists: " + employeeNo);
        }
        if (request.email() != null && employeeRepository.existsByEmail(request.email())) {
            throw new HmsDomainException(CONFLICT, "Employee email already exists: " + request.email());
        }

        Role role = roleRepository.findById(request.roleId())
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Role not found"));

        Employee employee = employeeRepository.save(Employee.builder()
                .employeeNo(employeeNo)
                .firstName(request.firstName())
                .lastName(request.lastName())
                .middleName(request.middleName())
                .middleInitial(request.middleInitial())
                .suffix(request.suffix())
                .email(request.email())
                .phone(request.phone())
                .positionTitle(request.positionTitle())
                .department(request.departmentId() == null ? null : findDepartment(request.departmentId()))
                .hiredAt(request.hiredAt())
                .employmentStatus(request.employmentStatus())
                .build());
        if (employeeNo == null) {
            employee.setEmployeeNo(generateEmployeeNo(employee.getId()));
        }

        employeeRoleRepository.save(EmployeeRole.builder()
                .employee(employee)
                .role(role)
                .build());

        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action("CREATE_EMPLOYEE")
                .entityType("EMPLOYEE")
                .entityId(employee.getId())
                .description("Created employee " + PersonNames.of(employee))
                .newValues(snapshot(employee, role))
                .build());

        return toResponse(employee, role);
    }

    @Override
    @Transactional(readOnly = true)
    public EmployeeResponse getEmployee(Long employeeId) {
        return toResponse(findEmployee(employeeId), findAssignedRole(employeeId));
    }

    @Override
    @Transactional(readOnly = true)
    public PageResponse<EmployeeResponse> search(String q, Long roleId, int page, int size) {
        String text = TextValues.trimToNull(q);
        Specification<Employee> matching = (root, query, cb) -> {
            List<Predicate> all = new ArrayList<>();
            if (text != null) {
                String pattern = "%" + text.toLowerCase(Locale.ROOT) + "%";
                Expression<String> name = cb.concat(cb.concat(root.get("firstName"), " "), root.get("lastName"));
                all.add(cb.or(cb.like(cb.lower(name), pattern), cb.like(cb.lower(root.get("employeeNo")), pattern)));
            }
            if (roleId != null) {
                Subquery<Long> withRole = query.subquery(Long.class);
                Root<EmployeeRole> assignment = withRole.from(EmployeeRole.class);
                withRole.select(assignment.get("employee").get("id"))
                        .where(cb.equal(assignment.get("role").get("id"), roleId));
                all.add(root.get("id").in(withRole));
            }
            return cb.and(all.toArray(Predicate[]::new));
        };
        Page<Employee> found = employeeRepository.findAll(matching, PageRequest.of(Math.max(page, 0),
                Math.clamp(size, 1, MAX_PAGE_SIZE), Sort.by("lastName", "firstName", "id")));
        List<Long> ids = found.map(Employee::getId).toList();
        Map<Long, Role> roles = employeeRoleRepository.findByEmployeeIdIn(ids).stream()
                .collect(Collectors.toMap(row -> row.getEmployee().getId(), EmployeeRole::getRole));
        Map<Long, DoctorProfile> doctors = doctorProfileRepository.findByEmployeeIdIn(ids).stream()
                .collect(Collectors.toMap(row -> row.getEmployee().getId(), row -> row));
        Map<Long, NurseProfile> nurses = nurseProfileRepository.findByEmployeeIdIn(ids).stream()
                .collect(Collectors.toMap(row -> row.getEmployee().getId(), row -> row));
        Map<Long, String> photos = employeePhotos.urls(ids);
        return PageResponse.of(found, employee -> toResponse(employee, roles.get(employee.getId()),
                doctors.get(employee.getId()), nurses.get(employee.getId()), photos.get(employee.getId())));
    }

    @Override
    @Transactional
    public EmployeeResponse updateEmployee(Long employeeId, UpdateEmployeeRequest request) {
        Employee employee = findEmployee(employeeId);
        Role role = findAssignedRole(employeeId);
        requireChangeable(role);
        Map<String, Object> oldValues = snapshot(employee, role);
        String middleName = TextValues.trimToNull(request.middleName());
        if (!Objects.equals(middleName, employee.getMiddleName())) {
            employee.setMiddleInitial(null); // Names are shown with the initial of the middle name.
        }
        employee.setFirstName(request.firstName().trim());
        employee.setLastName(request.lastName().trim());
        employee.setMiddleName(middleName);
        employee.setSuffix(TextValues.trimToNull(request.suffix()));
        employee.setPhone(TextValues.trimToNull(request.phone()));
        employee.setPositionTitle(TextValues.trimToNull(request.positionTitle()));
        employee.setHiredAt(request.hiredAt());
        if (request.departmentId() != null) {
            employee.setDepartment(findDepartment(request.departmentId()));
        }
        if (TextValues.trimToNull(request.employmentStatus()) != null) {
            employee.setEmploymentStatus(request.employmentStatus().trim());
        }
        employeeRepository.saveAndFlush(employee);
        Map<String, Object> newValues = snapshot(employee, role);
        if (!newValues.equals(oldValues)) {
            audit("UPDATE_EMPLOYEE", "Updated employee " + PersonNames.of(employee), employeeId, oldValues, newValues);
        }

        if (request.roleId() != null && (role == null || !request.roleId().equals(role.getId()))) {
            // A role decides what the person may do in the whole system, so EDIT is not enough.
            if (!rbac.can("EMPLOYEES", "MANAGE")) {
                throw new HmsDomainException(FORBIDDEN, "You cannot change a person's role");
            }
            changeRole(employeeId, request.roleId());
        }
        Role current = findAssignedRole(employeeId);
        if (request.doctor() != null && hasRole(current, StaffRoleCatalog.DOCTOR)) {
            saveDoctorProfile(employeeId, request.doctor());
        }
        if (request.nurse() != null && hasRole(current, StaffRoleCatalog.NURSE)) {
            saveNurseProfile(employeeId, request.nurse());
        }
        return toResponse(employee, current);
    }

    @Override
    @Transactional
    public EmployeeResponse changeRole(Long employeeId, Long roleId) {
        Employee employee = findEmployee(employeeId);
        Role role = roleRepository.findById(roleId)
                .filter(found -> !StaffRoleCatalog.NO_ROLE.equalsIgnoreCase(found.getName()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Role not found"));
        Role oldRole = findAssignedRole(employeeId);
        requireChangeable(oldRole);
        if (isSuperAdmin(role) && !rbac.isSuperAdmin()) {
            throw new HmsDomainException(FORBIDDEN, "Only a super admin can give the super admin role");
        }
        User account = userRepository.findByEmployeeId(employeeId).orElse(null);
        if (account != null && account.getId().equals(currentUserService.requireUser().getId())) {
            throw new HmsDomainException(CONFLICT, "You cannot change your own role");
        }
        Map<String, Object> oldValues = snapshot(employee, oldRole);
        EmployeeRole assignment = employeeRoleRepository.findByEmployeeId(employeeId)
                .orElseGet(() -> EmployeeRole.builder().employee(employee).build());
        assignment.setRole(role);
        employeeRoleRepository.saveAndFlush(assignment);
        if (account != null) {
            account.setRole(role);
            userRepository.saveAndFlush(account);
        }
        staffProfileService.syncActive(employeeId, role, account == null || Boolean.TRUE.equals(account.getIsActive()));
        audit("CHANGE_ROLE", "Changed the role of " + PersonNames.of(employee), employeeId, oldValues, snapshot(employee, role));
        return toResponse(employee, role);
    }

    /** From the ID, like a patient number, for example EMP-000012. Skips a number that was entered by hand. */
    private String generateEmployeeNo(long id) {
        String employeeNo = "EMP-%06d".formatted(id);
        for (int i = 2; employeeRepository.existsByEmployeeNo(employeeNo); i++) {
            employeeNo = "EMP-%06d-%d".formatted(id, i);
        }
        return employeeNo;
    }

    private String departmentName(Employee employee) {
        return employee.getDepartment() == null ? null : employee.getDepartment().getName();
    }

    private Department findDepartment(Long departmentId) {
        return departmentRepository.findById(departmentId)
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Department not found"));
    }

    private void saveDoctorProfile(Long employeeId, UpdateEmployeeRequest.Doctor doctor) {
        CreateDoctorProfileRequest profile = new CreateDoctorProfileRequest(doctor.specialty(),
                doctor.licenseNo(), doctor.prcNo(), doctor.room());
        if (doctorProfileRepository.existsByEmployeeId(employeeId)) {
            staffProfileService.updateDoctorProfile(employeeId, profile);
        } else {
            staffProfileService.createDoctorProfile(employeeId, profile);
        }
    }

    private void saveNurseProfile(Long employeeId, UpdateEmployeeRequest.Nurse nurse) {
        CreateNurseProfileRequest profile = new CreateNurseProfileRequest(nurse.licenseNo());
        if (nurseProfileRepository.existsByEmployeeId(employeeId)) {
            staffProfileService.updateNurseProfile(employeeId, profile);
        } else {
            staffProfileService.createNurseProfile(employeeId, profile);
        }
    }

    private Employee findEmployee(Long employeeId) {
        return employeeRepository.findById(employeeId)
                .orElseThrow(() -> new HmsDomainException(NOT_FOUND, "Employee not found"));
    }

    /** Staff added before roles were kept on the employee have only the role of their account. */
    private Role findAssignedRole(Long employeeId) {
        return employeeRoleRepository.findByEmployeeId(employeeId).map(EmployeeRole::getRole)
                .or(() -> userRepository.findByEmployeeId(employeeId).map(User::getRole))
                .orElse(null);
    }

    @Override
    @Transactional(readOnly = true)
    public void requireChangeable(Long employeeId) {
        requireChangeable(findAssignedRole(employeeId));
    }

    private void requireChangeable(Role current) {
        if (isSuperAdmin(current) && !rbac.isSuperAdmin()) {
            throw new HmsDomainException(FORBIDDEN, "Only a super admin can change a super admin");
        }
    }

    private boolean isSuperAdmin(Role role) {
        return hasRole(role, StaffRoleCatalog.SUPER_ADMIN);
    }

    private boolean hasRole(Role role, String name) {
        return role != null && name.equalsIgnoreCase(role.getName());
    }

    private Map<String, Object> snapshot(Employee employee, Role role) {
        Map<String, Object> values = new LinkedHashMap<>();
        values.put("employeeNo", employee.getEmployeeNo());
        values.put("name", PersonNames.of(employee));
        values.put("phone", employee.getPhone());
        values.put("positionTitle", employee.getPositionTitle());
        values.put("department", departmentName(employee));
        values.put("hiredAt", employee.getHiredAt());
        values.put("employmentStatus", employee.getEmploymentStatus());
        values.put("role", role == null ? null : role.getName());
        return values;
    }

    private void audit(String action, String description, Long employeeId, Map<String, Object> oldValues, Map<String, Object> newValues) {
        auditService.log(AuditLogRequest.builder()
                .module("STAFF")
                .action(action)
                .entityType("EMPLOYEE")
                .entityId(employeeId)
                .description(description)
                .oldValues(oldValues)
                .newValues(newValues)
                .build());
    }

    private EmployeeResponse toResponse(Employee employee, Role role) {
        return toResponse(employee, role, doctorProfileRepository.findByEmployeeId(employee.getId()).orElse(null),
                nurseProfileRepository.findByEmployeeId(employee.getId()).orElse(null), employeePhotos.url(employee.getId()));
    }

    private EmployeeResponse toResponse(Employee employee, Role role, DoctorProfile doctor, NurseProfile nurse, String photoUrl) {
        return new EmployeeResponse(
                employee.getId(),
                employee.getEmployeeNo(),
                employee.getFirstName(),
                employee.getLastName(),
                employee.getMiddleName(),
                employee.getMiddleInitial(),
                employee.getSuffix(),
                employee.getEmail(),
                employee.getPhone(),
                employee.getPositionTitle(),
                employee.getDepartment() == null ? null : employee.getDepartment().getId(),
                departmentName(employee),
                employee.getHiredAt(),
                employee.getEmploymentStatus(),
                role == null ? null : role.getId(),
                role == null ? null : role.getName(),
                PersonNames.of(employee),
                StaffProfileServiceImpl.toResponse(doctor),
                StaffProfileServiceImpl.toResponse(nurse),
                photoUrl
        );
    }
}
