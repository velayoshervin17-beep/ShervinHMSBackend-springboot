package com.shervin_hms_project.hms.notification.listener;

import com.shervin_hms_project.hms.config.RbacCatalog;
import com.shervin_hms_project.hms.notification.event.DischargeRequestedEvent;
import com.shervin_hms_project.hms.notification.event.DoctorAwayEvent;
import com.shervin_hms_project.hms.notification.event.LeaveDecidedEvent;
import com.shervin_hms_project.hms.notification.event.LeaveRequestedEvent;
import com.shervin_hms_project.hms.notification.event.NurseAwayEvent;
import com.shervin_hms_project.hms.notification.event.NurseCoverChangedEvent;
import com.shervin_hms_project.hms.notification.event.PatientAlertReportedEvent;
import com.shervin_hms_project.hms.notification.event.UserRegisteredEvent;
import com.shervin_hms_project.hms.notification.service.NotificationCommand;
import com.shervin_hms_project.hms.notification.service.NotificationService;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;

class NotificationEventListenerTest {

    @Test
    void onUserRegistered_notifiesActiveSuperAdmins() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationEventListener listener = new NotificationEventListener(notificationService);

        listener.onUserRegistered(new UserRegisteredEvent(42L, "nurse@hms.local", "NURSE", null));

        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyRole(eq(RbacCatalog.ROLE_SUPER_ADMIN), captor.capture());

        NotificationCommand command = captor.getValue();
        assertEquals("USER_REGISTERED", command.type());
        assertEquals("New user registered", command.title());
        assertEquals("nurse@hms.local was registered with role NURSE.", command.message());
        assertEquals("USER", command.referenceType());
        assertEquals(42L, command.referenceId());
        assertEquals(null, command.triggeredByUserId());
        assertFalse(command.includeTriggeringUser());
    }

    @Test
    void onPatientAlertReported_notifiesTheDoctorOrFallsBackToSupervisors() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationEventListener listener = new NotificationEventListener(notificationService);

        listener.onPatientAlertReported(
                new PatientAlertReportedEvent(1L, "ADM-2026-00001", "FALL_INJURY", true, 7L, 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyUser(eq(7L), captor.capture());
        assertEquals("A patient concern (fall injury) was reported for admission ADM-2026-00001.", captor.getValue().message());

        listener.onPatientAlertReported(
                new PatientAlertReportedEvent(2L, "ADM-2026-00001", "OTHER", false, null, 9L));
        verify(notificationService).notifyRole(eq("SUPERVISOR"), any(NotificationCommand.class));
    }

    @Test
    void onDischargeRequested_notifiesAdmissionStaff() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationEventListener listener = new NotificationEventListener(notificationService);

        listener.onDischargeRequested(new DischargeRequestedEvent(3L, "ADM-2026-00001", 7L));
        verify(notificationService).notifyRole(eq("ADMISSION"), any(NotificationCommand.class));
    }

    @Test
    void onNurseCoverChanged_tellsTheNurseWhoCovers() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationEventListener listener = new NotificationEventListener(notificationService);

        listener.onNurseCoverChanged(new NurseCoverChangedEvent(5L, 2, "Dec 28, morning shift", false, 7L, 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyUser(eq(7L), captor.capture());
        assertEquals("NURSE_COVER_ASSIGNED", captor.getValue().type());
        assertEquals("You cover 2 patients on Dec 28, morning shift.", captor.getValue().message());
    }

    @Test
    void onNurseCoverChanged_skipsANurseWithoutALogin() {
        NotificationService notificationService = mock(NotificationService.class);
        new NotificationEventListener(notificationService).onNurseCoverChanged(
                new NurseCoverChangedEvent(5L, 1, "Dec 28, morning shift", true, null, 9L));
        verifyNoInteractions(notificationService);
    }

    @Test
    void onDoctorAway_tellsTheFrontDeskWhatToMove() {
        NotificationService notificationService = mock(NotificationService.class);
        new NotificationEventListener(notificationService).onDoctorAway(new DoctorAwayEvent(4L, "Diego Reyes", 1, 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyRole(eq("FRONT_DESK"), captor.capture());
        assertEquals("Diego Reyes is on leave. 1 booked appointment needs another time.", captor.getValue().message());
    }

    @Test
    void onLeaveRequested_tellsWhoeverMayApprove() {
        NotificationService notificationService = mock(NotificationService.class);
        new NotificationEventListener(notificationService).onLeaveRequested(new LeaveRequestedEvent(4L, "Nina Cruz", "Dec 28 to Dec 29", java.util.List.of(3L, 5L), 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyUsers(eq(java.util.List.of(3L, 5L)), captor.capture());
        assertEquals("LEAVE_REQUESTED", captor.getValue().type());
        assertEquals("Nina Cruz asked for leave, Dec 28 to Dec 29.", captor.getValue().message());
    }

    @Test
    void onLeaveDecided_tellsWhoAsked() {
        NotificationService notificationService = mock(NotificationService.class);
        NotificationEventListener listener = new NotificationEventListener(notificationService);
        listener.onLeaveDecided(new LeaveDecidedEvent(4L, "Dec 28", true, 7L, 9L));
        listener.onLeaveDecided(new LeaveDecidedEvent(5L, "Dec 28", false, null, 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyUser(eq(7L), captor.capture());
        assertEquals("Your leave was approved: Dec 28.", captor.getValue().message());
    }

    @Test
    void onNurseAway_tellsSupervisorsToChooseCover() {
        NotificationService notificationService = mock(NotificationService.class);
        new NotificationEventListener(notificationService).onNurseAway(new NurseAwayEvent(4L, "Nina Cruz", "Dec 28", 2, 9L));
        ArgumentCaptor<NotificationCommand> captor = ArgumentCaptor.forClass(NotificationCommand.class);
        verify(notificationService).notifyRole(eq("SUPERVISOR"), captor.capture());
        assertEquals("Nina Cruz is away, Dec 28. 2 patient shifts need cover.", captor.getValue().message());
    }
}
