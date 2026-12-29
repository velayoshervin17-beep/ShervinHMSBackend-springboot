package com.shervin_hms_project.hms.notification.listener;

import com.shervin_hms_project.hms.notification.event.AppointmentRescheduledEvent;
import com.shervin_hms_project.hms.notification.service.NotificationCommand;
import com.shervin_hms_project.hms.notification.service.NotificationService;
import org.junit.jupiter.api.Test;

import java.time.LocalDateTime;

import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoMoreInteractions;

class AppointmentRescheduledNotificationTest {

    private final NotificationService notifications = mock(NotificationService.class);
    private final NotificationEventListener listener = new NotificationEventListener(notifications);

    @Test
    void theSameDoctorIsToldOnce() {
        listener.onAppointmentRescheduled(event(false, 1L, 1L));
        verify(notifications).notifyUser(eq(1L), any(NotificationCommand.class));
        verifyNoMoreInteractions(notifications);
    }

    @Test
    void bothDoctorsAreToldWhenTheDoctorChanges() {
        listener.onAppointmentRescheduled(event(true, 1L, 2L));
        verify(notifications).notifyUser(eq(1L), any(NotificationCommand.class));
        verify(notifications).notifyUser(eq(2L), any(NotificationCommand.class));
    }

    @Test
    void aDoctorWithoutALoginIsSkipped() {
        listener.onAppointmentRescheduled(event(true, null, 2L));
        verify(notifications).notifyUser(eq(2L), any(NotificationCommand.class));
        verifyNoMoreInteractions(notifications);
    }

    private static AppointmentRescheduledEvent event(boolean doctorChanged, Long previousDoctor, Long newDoctor) {
        LocalDateTime visit = LocalDateTime.of(2027, 1, 4, 9, 0);
        return new AppointmentRescheduledEvent(5L, "APT-2027-00001", visit, visit.plusDays(2), doctorChanged, previousDoctor, newDoctor, 9L);
    }
}
