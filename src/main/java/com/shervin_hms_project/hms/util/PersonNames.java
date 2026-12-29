package com.shervin_hms_project.hms.util;

import com.shervin_hms_project.hms.entity.Employee;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;

import java.util.stream.Collectors;
import java.util.stream.Stream;

/** Builds display names from stored name parts. The parts stay the source of truth. */
public final class PersonNames {

    private PersonNames() {
    }

    public static String fullName(String firstName, String middleName, String middleInitial,
                                  String lastName, String suffix) {
        return Stream.of(firstName, middle(middleName, middleInitial), lastName, suffix)
                .filter(part -> part != null && !part.isBlank())
                .map(String::trim)
                .collect(Collectors.joining(" "));
    }

    public static String of(Patient patient) {
        return fullName(patient.getFirstName(), patient.getMiddleName(), patient.getMiddleInitial(),
                patient.getLastName(), patient.getSuffix());
    }

    public static String of(Employee employee) {
        return fullName(employee.getFirstName(), employee.getMiddleName(), employee.getMiddleInitial(),
                employee.getLastName(), employee.getSuffix());
    }

    public static String of(User user) {
        if (user == null) {
            return null;
        }
        return user.getEmployee() == null ? user.getEmail() : of(user.getEmployee());
    }

    private static String middle(String middleName, String middleInitial) {
        if (middleInitial != null && !middleInitial.isBlank()) {
            String initial = middleInitial.trim();
            return initial.endsWith(".") ? initial : initial + ".";
        }
        return middleName == null || middleName.isBlank() ? null : middleName.trim().charAt(0) + ".";
    }
}
