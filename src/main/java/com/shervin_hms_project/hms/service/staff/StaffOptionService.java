package com.shervin_hms_project.hms.service.staff;

import com.shervin_hms_project.hms.dto.staff.DepartmentOption;
import com.shervin_hms_project.hms.dto.staff.StaffOption;
import com.shervin_hms_project.hms.dto.ward.WardOption;
import com.shervin_hms_project.hms.entity.Department;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.PhysicianSchedule;
import com.shervin_hms_project.hms.repository.DepartmentRepository;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.NurseProfileRepository;
import com.shervin_hms_project.hms.repository.PhysicianScheduleRepository;
import com.shervin_hms_project.hms.repository.WardRepository;
import com.shervin_hms_project.hms.util.PersonNames;
import lombok.RequiredArgsConstructor;
import org.springframework.data.domain.Sort;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

/** Lists for doctor, nurse, department and ward pickers: names only, no contact or licence details. */
@Service
@RequiredArgsConstructor
public class StaffOptionService {

    private static final List<String> DAY_ORDER = List.of("MON", "TUE", "WED", "THU", "FRI", "SAT", "SUN");

    private final DoctorProfileRepository doctorProfileRepository;
    private final NurseProfileRepository nurseProfileRepository;
    private final DepartmentRepository departmentRepository;
    private final WardRepository wardRepository;
    private final PhysicianScheduleRepository scheduleRepository;

    @Transactional(readOnly = true)
    public List<StaffOption> getDoctors() {
        Map<Long, Set<String>> daysByDoctor = scheduleRepository.findActiveForActiveDoctors().stream()
                .collect(Collectors.groupingBy(s -> s.getDoctorProfile().getId(),
                        Collectors.flatMapping(s -> s.getDays().stream(), Collectors.toSet())));
        return doctorProfileRepository.findActive().stream()
                .map(doctor -> {
                    Department department = doctor.getEmployee().getDepartment();
                    List<String> days = DAY_ORDER.stream()
                            .filter(daysByDoctor.getOrDefault(doctor.getId(), Set.of())::contains)
                            .toList();
                    return new StaffOption(doctor.getId(), PersonNames.of(doctor.getEmployee()),
                            department == null ? null : department.getId(),
                            department == null ? null : department.getName(),
                            doctor.getSpecialty(), days);
                })
                .toList();
    }

    @Transactional(readOnly = true)
    public List<StaffOption> getNurses() {
        return nurseProfileRepository.findActive().stream()
                .map(nurse -> option(nurse.getId(), nurse.getEmployee(), null))
                .toList();
    }

    private StaffOption option(Long profileId, Employee employee, String detail) {
        Department department = employee.getDepartment();
        return new StaffOption(profileId, PersonNames.of(employee), department == null ? null : department.getId(),
                department == null ? null : department.getName(), detail);
    }

    @Transactional(readOnly = true)
    public List<DepartmentOption> getDepartments() {
        return departmentRepository.findAll(Sort.by("name")).stream()
                .map(department -> new DepartmentOption(department.getId(), department.getCode(), department.getName()))
                .toList();
    }

    @Transactional(readOnly = true)
    public List<WardOption> getWards() {
        return wardRepository.findAllByOrderByNameAsc().stream()
                .filter(ward -> Boolean.TRUE.equals(ward.getActive()))
                .map(ward -> new WardOption(ward.getId(), ward.getName()))
                .toList();
    }
}
