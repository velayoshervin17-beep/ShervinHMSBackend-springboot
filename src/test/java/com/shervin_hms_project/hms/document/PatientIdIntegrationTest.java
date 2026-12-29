package com.shervin_hms_project.hms.document;

import com.shervin_hms_project.hms.audit.AuditLog;
import com.shervin_hms_project.hms.entity.Patient;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import org.junit.jupiter.api.Test;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotEquals;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class PatientIdIntegrationTest extends DocumentTestBase {

    private static final String NUMBER = "1234567890123407";

    @Test
    void anIdIsSavedWithItsPictureAndOnlyTheLastFourCharactersAreShown() throws Exception {
        assertEquals(false, read(call(frontDesk, HttpMethod.GET, ids(patient), null, 200), "$.complete"));
        String picture = picture(frontDesk, patient, FakeStorage.JPEG);
        String saved = call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("NATIONAL_ID", "1234-5678-9012-3407", picture, true), 200);
        assertEquals(true, read(saved, "$.complete"));
        assertEquals("•••• 3407", read(saved, "$.ids[0].maskedNumber"));
        assertEquals("FRONT_DESK Tester", read(saved, "$.ids[0].consentRecordedBy"));
        assertFalse(saved.contains(NUMBER));
        assertFalse(call(admissionStaff, HttpMethod.GET, ids(patient), null, 200).contains(NUMBER));

        call(admissionStaff, HttpMethod.POST, DOCUMENTS + "/" + picture + "/link", "{" + ofPatient(patient) + "}", 200);
        assertEquals(NUMBER, read(call(admissionStaff, HttpMethod.POST, ids(patient) + "/1/number", null, 200), "$.number"));

        List<AuditLog> entries = auditOf("PATIENT", patient.getId());
        String name = " patient Liza Fernando (" + patient.getPatientNo() + ")";
        assertEquals(List.of("Added an ID to" + name, "Opened an ID of" + name, "Showed the full number of an ID of" + name),
                entries.stream().map(AuditLog::getDescription).toList());
        assertTrue(entries.stream().allMatch(entry -> entry.getModule().equals("PATIENT_IDS")
                && entry.getOldValues().isEmpty() && entry.getNewValues().isEmpty() && !entry.getDescription().contains("3407")));
    }

    @Test
    void withoutThePermissionTheApiRefuses() throws Exception {
        String picture = picture(frontDesk, patient, FakeStorage.JPEG);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("NATIONAL_ID", NUMBER, picture, true), 200);
        for (User other : List.of(doctor, nurse, createUser("SUPERVISOR"))) {
            call(other, HttpMethod.GET, ids(patient), null, 403);
            call(other, HttpMethod.GET, "/api/patient-id-types", null, 403);
            call(other, HttpMethod.PUT, ids(patient) + "/2", body("SSS", "3412345678", null, false), 403);
            call(other, HttpMethod.DELETE, ids(patient) + "/1", null, 403);
            call(other, HttpMethod.POST, ids(patient) + "/1/number", null, 403);
            call(other, HttpMethod.POST, "/api/patient-ids/same", body("NATIONAL_ID", NUMBER, null, false), 403);
            call(other, HttpMethod.POST, DOCUMENTS + "/" + picture + "/link", "{" + ofPatient(patient) + "}", 403);
            requestUpload(other, ofPatient(patient), 403, file("PATIENT_ID", "id.jpg", "image/jpeg", 10));
        }
        call(createUser("SUPER_ADMIN"), HttpMethod.GET, ids(patient), null, 200);
        call(admin, HttpMethod.GET, ids(patient), null, 200);
        assertEquals(18, (int) read(call(admin, HttpMethod.GET, "/api/patient-id-types", null, 200), "$.length()"));
        // Pictures of IDs are not among the medical documents.
        assertEquals("[]", call(doctor, HttpMethod.GET, DOCUMENTS + "?patientId=" + patient.getId(), null, 200));
    }

    @Test
    void wrongNumbersAreRefusedAndTheSameNumberOnlyWarns() throws Exception {
        assertEquals("This looks like the 12-digit PhilSys Number. Enter the 16-digit card number instead.",
                read(call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("NATIONAL_ID", "123456789012", null, false), 400), "$.message"));
        assertEquals("Check the number. PRC ID has 7 digits.",
                read(call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PRC", "12", null, false), 400), "$.message"));
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PRC", null, null, false), 400);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/4", body("PRC", "1234567", null, false), 400);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/0", body("PRC", "1234567", null, false), 400);
        call(frontDesk, HttpMethod.PUT, "/api/patients/999999999/ids/1", body("PRC", "1234567", null, false), 404);

        call(frontDesk, HttpMethod.PUT, ids(otherPatient) + "/2", body("PHILHEALTH", "12-345678901-2", null, false), 200);
        assertEquals(false, read(call(frontDesk, HttpMethod.GET, ids(otherPatient), null, 200), "$.complete"), "Only the main ID counts");
        String check = "{\"type\":\"PHILHEALTH\",\"number\":\"123456789012\",\"patientId\":%d}";
        String same = call(frontDesk, HttpMethod.POST, "/api/patient-ids/same", check.formatted(patient.getId()), 200);
        assertEquals(List.of(otherPatient.getPatientNo()), read(same, "$[*].patientNo"));
        assertEquals("[]", call(frontDesk, HttpMethod.POST, "/api/patient-ids/same", check.formatted(otherPatient.getId()), 200));
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PHILHEALTH", "123456789012", null, false), 200);
    }

    @Test
    void aPictureNeedsConsentAndCannotBeTakenFromSomeoneElse() throws Exception {
        String picture = picture(frontDesk, patient, FakeStorage.JPEG);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PRC", "1234567", picture, false), 400);
        call(frontDesk, HttpMethod.PUT, ids(otherPatient) + "/1", body("PRC", "1234567", picture, true), 400);
        call(admissionStaff, HttpMethod.PUT, ids(patient) + "/1", body("PRC", "1234567", picture, true), 400);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PRC", "1234567", UUID.randomUUID().toString(), true), 400);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("PRC", "1234567", picture, true), 200);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/2", body("PRC", "1234567", picture, true), 409);

        String notAPicture = picture(frontDesk, patient, FakeStorage.PDF);
        assertTrue(this.message(call(frontDesk, HttpMethod.PUT, ids(patient) + "/2", body("PRC", "1234567", notAPicture, true), 400)).startsWith("The file is damaged"));
        requestUpload(frontDesk, ofPatient(patient), 400, file("PATIENT_ID", "id.pdf", "application/pdf", 10));
        String upload = requestUpload(frontDesk, ofPatient(patient), 201, file("PATIENT_ID", "id.jpg", "image/jpeg", 10));
        complete(frontDesk, ofPatient(patient), upload, 409);
    }

    @Test
    void editingKeepsWhatWasNotChangedAndRemovingTakesThePictureAway() throws Exception {
        String first = picture(frontDesk, patient, FakeStorage.JPEG);
        call(frontDesk, HttpMethod.PUT, ids(patient) + "/1", body("NATIONAL_ID", NUMBER, first, true), 200);
        String edited = call(admissionStaff, HttpMethod.PUT, ids(patient) + "/1", body("NATIONAL_ID", null, first, false), 200);
        assertEquals("•••• 3407", read(edited, "$.ids[0].maskedNumber"));
        assertEquals("FRONT_DESK Tester", read(edited, "$.ids[0].consentRecordedBy"), "The first consent stays");
        call(admissionStaff, HttpMethod.PUT, ids(patient) + "/1", body("UMID", null, first, false), 400);

        String second = picture(admissionStaff, patient, FakeStorage.PNG);
        edited = call(admissionStaff, HttpMethod.PUT, ids(patient) + "/1", body("UMID", "123456789012", second, true), 200);
        assertEquals("ADMISSION Tester", read(edited, "$.ids[0].consentRecordedBy"));
        assertEquals(DocumentStatus.DELETED, statusOf(first));
        call(admin, HttpMethod.DELETE, DOCUMENTS + "/" + second + "?patientId=" + patient.getId(), null, 409);

        assertEquals(false, read(call(admissionStaff, HttpMethod.DELETE, ids(patient) + "/1", null, 200), "$.complete"));
        assertEquals(DocumentStatus.DELETED, statusOf(second));
        call(admissionStaff, HttpMethod.POST, DOCUMENTS + "/" + second + "/link", "{" + ofPatient(patient) + "}", 404);
        call(admissionStaff, HttpMethod.DELETE, ids(patient) + "/1", null, 404);
        assertEquals(List.of("ADD_ID", "UPDATE_ID", "UPDATE_ID", "REMOVE_ID"),
                auditOf("PATIENT", patient.getId()).stream().map(AuditLog::getAction).toList());
        String none = call(admissionStaff, HttpMethod.PUT, ids(patient) + "/3", body("COMPANY", "ab-1", null, true), 200);
        assertNull(read(none, "$.ids[0].consentedAt"));
        assertEquals("••••", read(none, "$.ids[0].maskedNumber"));
        assertNotEquals("AB1", read(none, "$.ids[0].maskedNumber"));
    }

    private String picture(User as, Patient owner, byte[] content) throws Exception {
        String upload = requestUpload(as, ofPatient(owner), 201, file("PATIENT_ID", "id-front.jpg", content == FakeStorage.PNG ? "image/png" : "image/jpeg", content.length));
        send(upload, 0, content == FakeStorage.PNG ? "image/png" : "image/jpeg", content);
        return read(upload, "$.files[0].documentId");
    }

    private DocumentStatus statusOf(String documentId) {
        return documentRepository.findById(UUID.fromString(documentId)).orElseThrow().getStatus();
    }

    private String message(String json) {
        return read(json, "$.message");
    }

    private static String ids(Patient patient) {
        return "/api/patients/" + patient.getId() + "/ids";
    }

    private static String body(String type, String number, String picture, boolean agreed) {
        return "{\"type\":\"%s\",\"number\":%s,\"documentId\":%s,\"agreed\":%s}".formatted(type, quoted(number), quoted(picture), agreed);
    }

    private static String quoted(String value) {
        return value == null ? "null" : "\"" + value + "\"";
    }
}
