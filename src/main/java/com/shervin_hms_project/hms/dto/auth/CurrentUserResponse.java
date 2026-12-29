package com.shervin_hms_project.hms.dto.auth;

/** The signed-in user, for the React app. Profile ids are null when the user is not a doctor or nurse. */
public record CurrentUserResponse(
        Long userId,
        String email,
        String firstName,
        String lastName,
        String middleName,
        String middleInitial,
        String suffix,
        String displayName,
        Long employeeId,
        Long doctorProfileId,
        Long nurseProfileId,
        boolean mustChangePassword,
        RoleDto role,
        String photoUrl
) {
}
