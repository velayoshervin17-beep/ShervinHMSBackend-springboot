package com.shervin_hms_project.hms.security;

import com.shervin_hms_project.hms.audit.AuditContext;
import com.shervin_hms_project.hms.entity.DoctorProfile;
import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.exception.HmsDomainException;
import com.shervin_hms_project.hms.repository.DoctorProfileRepository;
import com.shervin_hms_project.hms.repository.UserRepository;
import lombok.RequiredArgsConstructor;
import org.springframework.stereotype.Component;

import java.util.Optional;

import static org.springframework.http.HttpStatus.BAD_REQUEST;
import static org.springframework.http.HttpStatus.FORBIDDEN;

/** Resolves the logged-in account, so clinical records are signed by the login and not by the request body. */
@Component
@RequiredArgsConstructor
public class CurrentUserService {

    private final AuditContext auditContext;
    private final UserRepository userRepository;
    private final DoctorProfileRepository doctorProfileRepository;

    public User requireUser() {
        Long userId = auditContext.currentUserId();
        if (userId == null) {
            throw new HmsDomainException(FORBIDDEN, "A logged-in user is required");
        }
        return userRepository.findById(userId)
                .orElseThrow(() -> new HmsDomainException(FORBIDDEN, "Logged-in user not found"));
    }

    public boolean isActiveDoctor() {
        Employee employee = requireUser().getEmployee();
        return employee != null && doctorProfileRepository.findByEmployeeId(employee.getId())
                .filter(doctor -> Boolean.TRUE.equals(doctor.getActive()))
                .isPresent();
    }

    /**
     * A doctor always signs as themselves. Other permitted users (for example an administrator)
     * must name the responsible doctor.
     */
    public DoctorProfile requireResponsibleDoctor(Long requestedDoctorProfileId) {
        Employee employee = requireUser().getEmployee();
        Optional<DoctorProfile> own = employee == null
                ? Optional.empty()
                : doctorProfileRepository.findByEmployeeId(employee.getId());

        if (own.isPresent()) {
            if (requestedDoctorProfileId != null && !requestedDoctorProfileId.equals(own.get().getId())) {
                throw new HmsDomainException(BAD_REQUEST, "Doctors can only sign as themselves");
            }
            return requireActive(own);
        }
        if (requestedDoctorProfileId == null) {
            throw new HmsDomainException(BAD_REQUEST, "doctorProfileId is required");
        }
        return requireActive(doctorProfileRepository.findById(requestedDoctorProfileId));
    }

    private DoctorProfile requireActive(Optional<DoctorProfile> profile) {
        return profile.filter(doctor -> Boolean.TRUE.equals(doctor.getActive()))
                .orElseThrow(() -> new HmsDomainException(BAD_REQUEST, "Active doctor profile not found"));
    }
}
