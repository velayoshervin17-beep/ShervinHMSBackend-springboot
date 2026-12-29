package com.shervin_hms_project.hms.notification.listener;

import com.shervin_hms_project.hms.config.RbacCatalog;
import com.shervin_hms_project.hms.notification.event.AdmissionRequestRejectedEvent;
import com.shervin_hms_project.hms.notification.event.AdmissionRequestedEvent;
import com.shervin_hms_project.hms.notification.event.AppointmentBookedEvent;
import com.shervin_hms_project.hms.notification.event.AppointmentRescheduledEvent;
import com.shervin_hms_project.hms.notification.event.DischargeRequestedEvent;
import com.shervin_hms_project.hms.notification.event.DoctorAwayEvent;
import com.shervin_hms_project.hms.notification.event.LeaveDecidedEvent;
import com.shervin_hms_project.hms.notification.event.LeaveRequestedEvent;
import com.shervin_hms_project.hms.notification.event.NurseAssignedEvent;
import com.shervin_hms_project.hms.notification.event.NurseAwayEvent;
import com.shervin_hms_project.hms.notification.event.NurseCoverChangedEvent;
import com.shervin_hms_project.hms.notification.event.PatientAdmittedEvent;
import com.shervin_hms_project.hms.notification.event.PatientAlertReportedEvent;
import com.shervin_hms_project.hms.notification.event.UserRegisteredEvent;
import com.shervin_hms_project.hms.notification.service.NotificationCommand;
import com.shervin_hms_project.hms.notification.service.NotificationService;
import com.shervin_hms_project.hms.util.StaffRoleCatalog;
import java.time.format.DateTimeFormatter;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Component;
import org.springframework.transaction.event.TransactionPhase;
import org.springframework.transaction.event.TransactionalEventListener;

import java.util.Locale;

@Component
@RequiredArgsConstructor
public class NotificationEventListener {

    private static final Logger log = LoggerFactory.getLogger(NotificationEventListener.class);

    private static final DateTimeFormatter VISIT_TIME = DateTimeFormatter.ofPattern("MMM d, yyyy 'at' h:mm a", Locale.ENGLISH);

    private final NotificationService notificationService;

    /**
     * Creates the notification before commit so notification rows participate in the same
     * business transaction (Approach 1). If notification creation fails, registration rolls back.
     */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onUserRegistered(UserRegisteredEvent event) {
        if (event == null || event.userId() == null) {
            log.warn("Skipping USER_REGISTERED notification: event payload is incomplete");
            return;
        }

        notificationService.notifyRole(
                RbacCatalog.ROLE_SUPER_ADMIN,
                NotificationCommand.builder()
                        .type("USER_REGISTERED")
                        .title("New user registered")
                        .message(StaffRoleCatalog.NO_ROLE.equals(event.roleName())
                                ? event.email() + " was added and has no role yet. Choose one under Employees."
                                : event.email() + " was registered with role " + event.roleName() + ".")
                        .referenceType("USER")
                        .referenceId(event.userId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    /** Messages carry the admission number, not the patient's name or clinical details. */
    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onPatientAlertReported(PatientAlertReportedEvent event) {
        NotificationCommand command = NotificationCommand.builder()
                .type("PATIENT_ALERT_REPORTED")
                .title(event.urgent() ? "Urgent patient alert" : "Patient alert reported")
                .message("A patient concern (" + event.category().replace('_', ' ').toLowerCase(Locale.ROOT) + ") was reported for admission "
                        + event.admissionNo() + ".")
                .referenceType("PATIENT_ALERT")
                .referenceId(event.alertId())
                .triggeredByUserId(event.triggeredByUserId())
                .includeTriggeringUser(false)
                .build();

        if (event.doctorUserId() != null) {
            notificationService.notifyUser(event.doctorUserId(), command);
        } else {
            // The attending doctor has no active login, so supervisors are told instead.
            notificationService.notifyRole(StaffRoleCatalog.SUPERVISOR, command);
        }
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onDischargeRequested(DischargeRequestedEvent event) {
        notificationService.notifyRole(
                StaffRoleCatalog.ADMISSION,
                NotificationCommand.builder()
                        .type("DISCHARGE_REQUESTED")
                        .title("Discharge requested")
                        .message("A doctor requested the discharge of admission " + event.admissionNo() + ".")
                        .referenceType("ADMISSION")
                        .referenceId(event.admissionId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAdmissionRequested(AdmissionRequestedEvent event) {
        notificationService.notifyRole(
                StaffRoleCatalog.ADMISSION,
                NotificationCommand.builder()
                        .type("ADMISSION_REQUESTED")
                        .title("Admission requested")
                        .message("A doctor sent an admission request with " + event.priority().toLowerCase(Locale.ROOT)
                                + " priority.")
                        .referenceType("ADMISSION_REQUEST")
                        .referenceId(event.admissionRequestId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAdmissionRequestRejected(AdmissionRequestRejectedEvent event) {
        if (event.doctorUserId() == null) {
            log.info("Skipping ADMISSION_REQUEST_DECIDED notification: the doctor has no active login");
            return;
        }
        notificationService.notifyUser(
                event.doctorUserId(),
                NotificationCommand.builder()
                        .type("ADMISSION_REQUEST_DECIDED")
                        .title("Admission request rejected")
                        .message("Your admission request was rejected.")
                        .referenceType("ADMISSION_REQUEST")
                        .referenceId(event.admissionRequestId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onPatientAdmitted(PatientAdmittedEvent event) {
        NotificationCommand command = NotificationCommand.builder()
                .type("PATIENT_ADMITTED")
                .title("Patient admitted")
                .message("Admission " + event.admissionNo() + " started in " + event.bed() + ".")
                .referenceType("ADMISSION")
                .referenceId(event.admissionId())
                .triggeredByUserId(event.triggeredByUserId())
                .includeTriggeringUser(false)
                .build();
        event.doctorUserIds().forEach(userId -> notificationService.notifyUser(userId, command));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAppointmentBooked(AppointmentBookedEvent event) {
        String visit = event.appointmentNo() + " for " + event.date().atTime(event.time()).format(VISIT_TIME);
        if (event.bookedByGuest()) {
            notificationService.notifyRole(StaffRoleCatalog.FRONT_DESK, appointmentBooked(event,
                    "Online booking to confirm", "A guest booked appointment " + visit + ". Contact the guest to confirm it."));
        }
        if (event.doctorUserId() == null) {
            log.info("Skipping APPOINTMENT_BOOKED notification: the doctor has no active login");
            return;
        }
        notificationService.notifyUser(event.doctorUserId(), appointmentBooked(event, "New appointment",
                event.bookedByGuest()
                        ? "A guest booked appointment " + visit + " with you. The front desk will confirm it."
                        : "Appointment " + event.appointmentNo() + " was booked with you for "
                                + event.date().atTime(event.time()).format(VISIT_TIME) + "."));
    }

    private NotificationCommand appointmentBooked(AppointmentBookedEvent event, String title, String message) {
        return NotificationCommand.builder()
                .type("APPOINTMENT_BOOKED")
                .title(title)
                .message(message)
                .referenceType("APPOINTMENT")
                .referenceId(event.appointmentId())
                .triggeredByUserId(event.triggeredByUserId())
                .includeTriggeringUser(false)
                .build();
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onAppointmentRescheduled(AppointmentRescheduledEvent event) {
        String from = event.previousVisit().format(VISIT_TIME);
        String to = event.newVisit().format(VISIT_TIME);
        if (event.doctorChanged()) {
            notifyRescheduled(event, event.previousDoctorUserId(), "Appointment moved to another doctor",
                    "Appointment " + event.appointmentNo() + " on " + from + " is no longer with you.");
            notifyRescheduled(event, event.newDoctorUserId(), "Appointment moved to you",
                    "Appointment " + event.appointmentNo() + " is now with you on " + to + ".");
        } else {
            notifyRescheduled(event, event.newDoctorUserId(), "Appointment rescheduled",
                    "Appointment " + event.appointmentNo() + " moved from " + from + " to " + to + ".");
        }
    }

    private void notifyRescheduled(AppointmentRescheduledEvent event, Long doctorUserId, String title, String message) {
        if (doctorUserId == null) {
            log.info("Skipping APPOINTMENT_RESCHEDULED notification: the doctor has no active login");
            return;
        }
        notificationService.notifyUser(doctorUserId, NotificationCommand.builder()
                .type("APPOINTMENT_RESCHEDULED")
                .title(title)
                .message(message)
                .referenceType("APPOINTMENT")
                .referenceId(event.appointmentId())
                .triggeredByUserId(event.triggeredByUserId())
                .includeTriggeringUser(false)
                .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onNurseAssigned(NurseAssignedEvent event) {
        if (event.nurseUserId() == null) {
            log.info("Skipping NURSE_ASSIGNED notification: the nurse has no active login");
            return;
        }
        notificationService.notifyUser(
                event.nurseUserId(),
                NotificationCommand.builder()
                        .type("NURSE_ASSIGNED")
                        .title("New patient assigned to you")
                        .message("You were assigned to admission " + event.admissionNo() + ".")
                        .referenceType("ADMISSION")
                        .referenceId(event.admissionId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onNurseCoverChanged(NurseCoverChangedEvent event) {
        if (event.nurseUserId() == null) {
            log.info("Skipping nurse cover notification: the nurse has no active login");
            return;
        }
        String patients = event.patients() == 1 ? "1 patient" : event.patients() + " patients";
        notificationService.notifyUser(
                event.nurseUserId(),
                NotificationCommand.builder()
                        .type(event.ended() ? "NURSE_COVER_ENDED" : "NURSE_COVER_ASSIGNED")
                        .title(event.ended() ? "You no longer cover a shift" : "You cover a shift")
                        .message((event.ended() ? "You no longer cover " : "You cover ") + patients + " on " + event.shift() + ".")
                        .referenceType("NURSE_COVER")
                        .referenceId(event.coverId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onDoctorAway(DoctorAwayEvent event) {
        notificationService.notifyRole(
                StaffRoleCatalog.FRONT_DESK,
                NotificationCommand.builder()
                        .type("DOCTOR_AWAY")
                        .title("Appointments to move")
                        .message(event.doctor() + " is on leave. " + (event.appointments() == 1
                                ? "1 booked appointment needs" : event.appointments() + " booked appointments need") + " another time.")
                        .referenceType("STAFF_ABSENCE")
                        .referenceId(event.absenceId())
                        .triggeredByUserId(event.triggeredByUserId())
                        .includeTriggeringUser(false)
                        .build());
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onLeaveRequested(LeaveRequestedEvent event) {
        notificationService.notifyUsers(event.approverUserIds(), aboutLeave("LEAVE_REQUESTED", "Leave to approve",
                event.name() + " asked for leave, " + event.days() + ".", event.absenceId(), event.triggeredByUserId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onLeaveDecided(LeaveDecidedEvent event) {
        if (event.staffUserId() == null) {
            log.info("Skipping leave notification: the person has no active login");
            return;
        }
        String answer = event.approved() ? "approved" : "declined";
        notificationService.notifyUser(event.staffUserId(), aboutLeave("LEAVE_DECIDED", "Leave " + answer,
                "Your leave was " + answer + ": " + event.days() + ".", event.absenceId(), event.triggeredByUserId()));
    }

    @TransactionalEventListener(phase = TransactionPhase.BEFORE_COMMIT)
    public void onNurseAway(NurseAwayEvent event) {
        notificationService.notifyRole(StaffRoleCatalog.SUPERVISOR, aboutLeave("NURSE_AWAY", "Choose cover",
                event.nurse() + " is away, " + event.days() + ". " + (event.patientShifts() == 1 ? "1 patient shift needs"
                        : event.patientShifts() + " patient shifts need") + " cover.", event.absenceId(), event.triggeredByUserId()));
    }

    private static NotificationCommand aboutLeave(String type, String title, String message, Long absenceId, Long triggeredBy) {
        return NotificationCommand.builder().type(type).title(title).message(message)
                .referenceType("STAFF_ABSENCE").referenceId(absenceId)
                .triggeredByUserId(triggeredBy).includeTriggeringUser(false).build();
    }
}
