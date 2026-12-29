package com.shervin_hms_project.hms.document;

import com.shervin_hms_project.hms.audit.AuditLog;
import com.shervin_hms_project.hms.entity.Document;
import com.shervin_hms_project.hms.entity.User;
import com.shervin_hms_project.hms.enums.DocumentStatus;
import com.shervin_hms_project.hms.service.document.DocumentCleanUp;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.http.HttpMethod;

import java.util.List;
import java.util.UUID;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNull;
import static org.junit.jupiter.api.Assertions.assertTrue;

class DocumentIntegrationTest extends DocumentTestBase {

    private static final long MB = 1024 * 1024;

    @Autowired private DocumentCleanUp cleanUp;

    @Test
    void aGroupOfFilesIsSavedWithOneAuditEntryWithoutFileNames() throws Exception {
        String owner = ofPatient(patient);
        String upload = requestUpload(doctor, owner, 201,
                file("LAB_RESULT", "C:\\\\scans\\\\cbc.pdf", "application/pdf", FakeStorage.PDF.length),
                file("IMAGING", "xray.jpg", "image/jpeg", FakeStorage.JPEG.length),
                file("IMAGING", "scan.png", "image/png", FakeStorage.PNG.length),
                file("MEDICAL_OTHER", "note.webp", "image/webp", FakeStorage.WEBP.length));
        assertEquals("PUT", read(upload, "$.files[0].method"));
        assertEquals("application/pdf", read(upload, "$.files[0].headers['Content-Type']"));
        assertFalse(upload.contains("cbc"), "The path must not contain the file name");
        send(upload, 0, "application/pdf", FakeStorage.PDF);
        send(upload, 1, "image/jpeg", FakeStorage.JPEG);
        send(upload, 2, "image/png", FakeStorage.PNG);
        send(upload, 3, "image/webp", FakeStorage.WEBP);
        assertEquals("[]", call(nurse, HttpMethod.GET, listOf(owner), null, 200), "Nothing is listed before it is complete");

        String first = complete(doctor, owner, upload, 200);
        assertEquals(4, (int) read(first, "$.saved"));
        String again = complete(doctor, owner, upload, 200);
        assertEquals(first, again);

        List<AuditLog> entries = auditOf("PATIENT", patient.getId());
        assertEquals(1, entries.size());
        AuditLog entry = entries.getFirst();
        assertEquals("Uploaded 4 files to patient Liza Fernando (" + patient.getPatientNo() + ")", entry.getDescription());
        assertEquals("PATIENTS", entry.getModule());
        assertTrue(entry.getOldValues().isEmpty() && entry.getNewValues().isEmpty());

        String list = call(nurse, HttpMethod.GET, listOf(owner), null, 200);
        assertEquals(4, (int) read(list, "$.length()"));
        assertEquals(List.of("cbc.pdf"), read(list, "$[?(@.type=='LAB_RESULT')].fileName"));
        assertEquals("DOCTOR Tester", read(list, "$[0].addedBy"));
    }

    @Test
    void oneFailedFileDoesNotStopTheOthersAndTryingAgainIsANewUpload() throws Exception {
        String owner = ofPatient(patient);
        String pdf = file("LAB_RESULT", "a.pdf", "application/pdf", FakeStorage.PDF.length);
        String upload = requestUpload(doctor, owner, 201, pdf, pdf, pdf);
        send(upload, 0, "application/pdf", FakeStorage.PDF);
        send(upload, 2, "application/pdf", FakeStorage.PDF);

        String result = complete(doctor, owner, upload, 200);
        assertEquals(2, (int) read(result, "$.saved"));
        assertEquals(List.of("The file did not arrive. It was not saved."), read(result, "$.files[?(@.saved==false)].problem"));
        // A file that arrives after its upload was completed stays out.
        send(upload, 1, "application/pdf", FakeStorage.PDF);
        assertEquals(2, (int) read(complete(doctor, owner, upload, 200), "$.saved"));

        upload(doctor, owner, "LAB_RESULT", "application/pdf", FakeStorage.PDF);
        String name = "to patient Liza Fernando (" + patient.getPatientNo() + ")";
        assertEquals(List.of("Uploaded 2 of 3 files " + name, "Uploaded 1 file " + name),
                auditOf("PATIENT", patient.getId()).stream().map(AuditLog::getDescription).toList());
        assertEquals(3, (int) read(call(doctor, HttpMethod.GET, listOf(owner), null, 200), "$.length()"));
    }

    @Test
    void whatArrivesMustBeWhatWasAnnounced() throws Exception {
        String owner = ofPatient(patient);
        String pdf = file("LAB_RESULT", "a.pdf", "application/pdf", FakeStorage.PDF.length);
        String upload = requestUpload(doctor, owner, 201, pdf, pdf, pdf,
                file("LAB_RESULT", "a.pdf", "application/pdf", 15 * MB));
        send(upload, 0, "application/pdf", "<html><script></scr".substring(0, FakeStorage.PDF.length).getBytes());
        send(upload, 1, "text/html", FakeStorage.PDF);
        storage.send(read(upload, "$.files[2].url"), "application/pdf", FakeStorage.PDF, 5);
        storage.send(read(upload, "$.files[3].url"), "application/pdf", FakeStorage.PDF, 15 * MB + 1);

        String result = complete(doctor, owner, upload, 200);
        assertEquals(0, (int) read(result, "$.saved"));
        assertEquals("The file is damaged or is not the type its name says. It was not saved.", problem(result, upload, 0));
        assertEquals("The file is damaged or is not the type its name says. It was not saved.", problem(result, upload, 1));
        assertEquals("The file did not arrive complete. It was not saved.", problem(result, upload, 2));
        assertEquals("The file is too large. The limit is 15 MB.", problem(result, upload, 3));
        AuditLog entry = auditOf("PATIENT", patient.getId()).getFirst();
        assertEquals("FAILED", entry.getStatus());
        assertTrue(entry.getDescription().startsWith("Uploaded 0 of 4 files to patient"));
    }

    @Test
    void filesAreRefusedBeforeALinkIsGiven() throws Exception {
        String owner = ofPatient(patient);
        assertRefused(doctor, owner, "The file is too large. The limit is 15 MB.", file("IMAGING", "a.pdf", "application/pdf", 15 * MB + 1));
        assertRefused(frontDesk, owner, "The photo is too large. The limit is 2 MB.", file("PATIENT_PHOTO", "a.jpg", "image/jpeg", 2 * MB + 1));
        assertRefused(admin, ofEmployee(nurse), "The photo is too large. The limit is 2 MB.", file("EMPLOYEE_PHOTO", "a.jpg", "image/jpeg", 2 * MB + 1));
        assertRefused(doctor, owner, "The file is empty", file("IMAGING", "a.pdf", "application/pdf", 0));
        assertRefused(doctor, owner, "Only PDF, JPEG, PNG and WebP files are accepted",
                file("IMAGING", "a.docx", "application/vnd.openxmlformats-officedocument.wordprocessingml.document", 10));
        assertRefused(frontDesk, owner, "Only JPEG, PNG and WebP pictures are accepted", file("PATIENT_PHOTO", "a.pdf", "application/pdf", 10));

        String pdf = file("IMAGING", "a.pdf", "application/pdf", 15 * MB);
        String[] ten = java.util.Collections.nCopies(10, pdf).toArray(String[]::new);
        assertEquals(10, (int) read(requestUpload(doctor, owner, 201, ten), "$.files.length()"));
        assertRefused(doctor, owner, "You can upload up to 10 files at a time", java.util.Collections.nCopies(11, pdf).toArray(String[]::new));
        String photo = file("PATIENT_PHOTO", "a.jpg", "image/jpeg", 2 * MB);
        requestUpload(frontDesk, owner, 201, photo);
        assertRefused(frontDesk, owner, "Choose one picture", photo, photo);
        // A type of another group cannot slip in behind an allowed one.
        requestUpload(doctor, owner, 400, pdf, photo);
        requestUpload(admin, ofEmployee(nurse), 400, pdf);
        requestUpload(doctor, ofPatient(patient) + "," + ofEmployee(nurse), 400, pdf);
        requestUpload(doctor, "\"admissionId\":1", 400, pdf);
        requestUpload(doctor, owner + ",\"admissionId\":999999999", 400, pdf);
        requestUpload(doctor, "\"patientId\":999999999", 404, pdf);
    }

    @Test
    void eachKindOfFileFollowsItsOwnPermission() throws Exception {
        String owner = ofPatient(patient);
        String medical = file("LAB_RESULT", "a.pdf", "application/pdf", 10);
        requestUpload(frontDesk, owner, 403, medical);
        requestUpload(admissionStaff, owner, 403, medical);
        String photo = file("PATIENT_PHOTO", "a.jpg", "image/jpeg", 10);
        requestUpload(nurse, owner, 403, photo);
        requestUpload(frontDesk, owner, 201, photo);
        requestUpload(doctor, ofEmployee(nurse), 403, file("EMPLOYEE_PHOTO", "a.jpg", "image/jpeg", 10));
        requestUpload(doctor, ofEmployee(nurse), 403, file("CONTRACT", "a.pdf", "application/pdf", 10));

        String lab = upload(doctor, owner, "LAB_RESULT", "application/pdf", FakeStorage.PDF);
        call(frontDesk, HttpMethod.GET, listOf(owner), null, 403);
        call(frontDesk, HttpMethod.GET, one(lab, owner), null, 403);
        call(frontDesk, HttpMethod.POST, DOCUMENTS + "/" + lab + "/link", "{" + owner + "}", 403);
        call(frontDesk, HttpMethod.PATCH, DOCUMENTS + "/" + lab, "{" + owner + ",\"type\":\"IMAGING\"}", 403);
        call(frontDesk, HttpMethod.DELETE, one(lab, owner), null, 403);

        String contract = upload(admin, ofEmployee(nurse), "CONTRACT", "application/pdf", FakeStorage.PDF);
        call(doctor, HttpMethod.GET, listOf(ofEmployee(nurse)), null, 403);
        call(nurse, HttpMethod.POST, DOCUMENTS + "/" + contract + "/link", "{" + ofEmployee(nurse) + "}", 403);
        assertEquals("Uploaded 1 file to employee NURSE Tester (" + nurse.getEmployee().getEmployeeNo() + ")",
                auditOf("EMPLOYEE", nurse.getEmployee().getId()).getFirst().getDescription());

        // Only a super admin changes the record of a super admin.
        User superAdmin = createUser("SUPER_ADMIN");
        requestUpload(admin, ofEmployee(superAdmin), 403, file("CONTRACT", "a.pdf", "application/pdf", 10));
        requestUpload(superAdmin, ofEmployee(superAdmin), 201, file("CONTRACT", "a.pdf", "application/pdf", 10));
    }

    @Test
    void aFileOfAnotherPatientIsNotFound() throws Exception {
        String owner = ofPatient(patient);
        String other = ofPatient(otherPatient);
        String lab = upload(doctor, owner, "LAB_RESULT", "application/pdf", FakeStorage.PDF);
        call(doctor, HttpMethod.GET, one(lab, other), null, 404);
        call(doctor, HttpMethod.POST, DOCUMENTS + "/" + lab + "/link", "{" + other + "}", 404);
        call(doctor, HttpMethod.PATCH, DOCUMENTS + "/" + lab, "{" + other + ",\"type\":\"IMAGING\"}", 404);
        call(doctor, HttpMethod.DELETE, one(lab, other), null, 404);
        call(admin, HttpMethod.GET, one(lab, ofEmployee(nurse)), null, 404);
        call(doctor, HttpMethod.GET, DOCUMENTS + "/" + lab, null, 400);
        call(doctor, HttpMethod.GET, one(UUID.randomUUID().toString(), owner), null, 404);

        String upload = requestUpload(doctor, owner, 201, file("LAB_RESULT", "a.pdf", "application/pdf", FakeStorage.PDF.length));
        send(upload, 0, "application/pdf", FakeStorage.PDF);
        complete(doctor, other, upload, 404);
        complete(createUser("DOCTOR"), owner, upload, 404);
        assertEquals(1, (int) read(complete(doctor, owner, upload, 200), "$.saved"));
    }

    @Test
    void openingChangingAndDeletingAFileIsLogged() throws Exception {
        String owner = ofPatient(patient);
        String lab = upload(doctor, owner, "LAB_RESULT", "application/pdf", FakeStorage.PDF);
        String link = DOCUMENTS + "/" + lab + "/link";
        String opened = call(nurse, HttpMethod.POST, link, "{" + owner + "}", 200);
        assertFalse(this.<String>text(opened, "$.url").contains("secret-name"));
        assertTrue(this.<String>text(call(nurse, HttpMethod.POST, link, "{" + owner + ",\"download\":true}", 200), "$.url").endsWith("secret-name.bin"));
        call(doctor, HttpMethod.PATCH, DOCUMENTS + "/" + lab, "{" + owner + ",\"type\":\"PATIENT_PHOTO\"}", 400);
        assertEquals("IMAGING", read(call(doctor, HttpMethod.PATCH, DOCUMENTS + "/" + lab, "{" + owner + ",\"type\":\"IMAGING\"}", 200), "$.type"));
        call(doctor, HttpMethod.DELETE, one(lab, owner), null, 204);
        call(doctor, HttpMethod.POST, link, "{" + owner + "}", 404);
        assertEquals("[]", call(doctor, HttpMethod.GET, listOf(owner), null, 200));
        assertEquals(DocumentStatus.DELETED, documentRepository.findById(UUID.fromString(lab)).orElseThrow().getStatus());
        assertEquals(1, storage.files.size(), "A deleted document keeps its file");

        List<AuditLog> entries = auditOf("PATIENT", patient.getId());
        assertEquals(List.of("UPLOAD_FILES", "OPEN_FILE", "DOWNLOAD_FILE", "CHANGE_FILE_TYPE", "DELETE_FILE"),
                entries.stream().map(AuditLog::getAction).toList());
        assertTrue(entries.stream().noneMatch(entry -> (entry.getDescription() + entry.getOldValues() + entry.getNewValues()).contains("secret-name")));
    }

    @Test
    void aNewPhotoReplacesTheOldOne() throws Exception {
        String owner = ofPatient(patient);
        String photo = DOCUMENTS + "/patient-photo?patientId=" + patient.getId();
        assertNull(read(call(frontDesk, HttpMethod.GET, photo, null, 200), "$.url"));
        String first = upload(frontDesk, owner, "PATIENT_PHOTO", "image/jpeg", FakeStorage.JPEG);
        String second = upload(frontDesk, owner, "PATIENT_PHOTO", "image/png", FakeStorage.PNG);
        assertEquals(DocumentStatus.DELETED, documentRepository.findById(UUID.fromString(first)).orElseThrow().getStatus());
        assertEquals("user-documents", documentRepository.findById(UUID.fromString(second)).orElseThrow().getBucket());
        assertTrue(this.<String>text(call(frontDesk, HttpMethod.GET, photo, null, 200), "$.url").contains("signed/user-documents/patient-photos/"));
        assertEquals(List.of("UPDATE_PHOTO", "UPDATE_PHOTO"), auditOf("PATIENT", patient.getId()).stream().map(AuditLog::getAction).toList(),
                "Looking at a photo is not logged");
    }

    @Test
    void aPhotoOfAnEmployeeIsPublicAndShownInEveryList() throws Exception {
        Long id = nurse.getEmployee().getId();
        assertNull(read(call(nurse, HttpMethod.GET, "/api/me", null, 200), "$.photoUrl"));
        String old = upload(admin, ofEmployee(nurse), "EMPLOYEE_PHOTO", "image/jpeg", FakeStorage.JPEG);
        upload(admin, ofEmployee(nurse), "EMPLOYEE_PHOTO", "image/webp", FakeStorage.WEBP);
        String url = read(call(nurse, HttpMethod.GET, "/api/me", null, 200), "$.photoUrl");
        assertTrue(url.startsWith("https://storage.test/public/avatars/employees/") && url.endsWith(".webp"), url);
        assertEquals(url, read(call(admin, HttpMethod.GET, "/api/employees/" + id, null, 200), "$.photoUrl"));
        assertEquals(List.of(url), read(call(admin, HttpMethod.GET, "/api/employees?size=200&q=NURSE", null, 200), "$.items[?(@.id==" + id + ")].photoUrl"));
        assertEquals(List.of(url), read(call(admin, HttpMethod.GET, "/api/users?q=" + nurse.getEmail(), null, 200), "$.items[*].photoUrl"));

        // Its address was public, so the replaced photo leaves storage at the next clean-up.
        Document replaced = documentRepository.findById(UUID.fromString(old)).orElseThrow();
        cleanUp.run();
        assertEquals(List.of("avatars/" + replaced.getPath()), storage.deleted);
    }

    @Test
    void unfinishedUploadsEndAfterTheirLinkHasExpired() throws Exception {
        String owner = ofPatient(patient);
        String pdf = file("LAB_RESULT", "a.pdf", "application/pdf", FakeStorage.PDF.length);
        String old = requestUpload(doctor, owner, 201, pdf);
        send(old, 0, "application/pdf", FakeStorage.PDF);
        String fresh = requestUpload(doctor, owner, 201, pdf);
        send(fresh, 0, "application/pdf", FakeStorage.PDF);
        String done = upload(doctor, owner, "LAB_RESULT", "application/pdf", FakeStorage.PDF);
        entityManager.createNativeQuery("update documents set created_at = created_at - interval '3 hours' where id in (?1, ?2)")
                .setParameter(1, UUID.fromString(read(old, "$.files[0].documentId"))).setParameter(2, UUID.fromString(done)).executeUpdate();

        cleanUp.run();
        cleanUp.run();
        assertEquals(1, storage.deleted.size());
        Document ended = documentRepository.findById(UUID.fromString(read(old, "$.files[0].documentId"))).orElseThrow();
        assertEquals(DocumentStatus.FAILED, ended.getStatus());
        assertEquals("user-documents/" + ended.getPath(), storage.deleted.getFirst());
        assertEquals(0, (int) read(complete(doctor, owner, old, 200), "$.saved"));
        assertEquals(1, (int) read(complete(doctor, owner, fresh, 200), "$.saved"));
        assertEquals(DocumentStatus.ACTIVE, documentRepository.findById(UUID.fromString(done)).orElseThrow().getStatus());
    }

    private void assertRefused(User as, String owner, String message, String... files) throws Exception {
        assertEquals(message, read(requestUpload(as, owner, 400, files), "$.message"));
    }

    private static String problem(String result, String upload, int index) {
        String id = read(upload, "$.files[" + index + "].documentId");
        List<String> problems = read(result, "$.files[?(@.documentId=='" + id + "')].problem");
        return problems.getFirst();
    }

    private static String listOf(String owner) {
        return DOCUMENTS + "?" + owner.replace("\"", "").replace(":", "=");
    }

    private static String one(String id, String owner) {
        return DOCUMENTS + "/" + id + "?" + owner.replace("\"", "").replace(":", "=");
    }

    private <T> T text(String json, String path) {
        return read(json, path);
    }
}
