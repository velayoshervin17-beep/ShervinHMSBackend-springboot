package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.AppointmentSource;
import com.shervin_hms_project.hms.enums.AppointmentStatus;
import com.shervin_hms_project.hms.enums.AppointmentType;
import com.shervin_hms_project.hms.enums.CancellationReason;
import com.shervin_hms_project.hms.enums.Sex;
import com.shervin_hms_project.hms.enums.VisitedBefore;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.FetchType;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.JoinColumn;
import jakarta.persistence.ManyToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;
import org.hibernate.annotations.Formula;

import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "appointments")
public class Appointment extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(name = "appointment_no", nullable = false, unique = true, length = 20)
    private String appointmentNo;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "patient_id")
    private Patient patient;

    @Column(name = "guest_first_name", length = 150)
    private String guestFirstName;

    @Column(name = "guest_middle_name", length = 100)
    private String guestMiddleName;

    @Column(name = "guest_last_name", length = 150)
    private String guestLastName;

    @Column(name = "guest_phone", length = 30)
    private String guestPhone;

    @Column(name = "guest_email", length = 150)
    private String guestEmail;

    @Column(name = "guest_birth_date")
    private LocalDate guestBirthDate;

    @Enumerated(EnumType.STRING)
    @Column(name = "guest_sex", length = 10)
    private Sex guestSex;

    @Column(name = "guest_address")
    private String guestAddress;

    @Enumerated(EnumType.STRING)
    @Column(name = "guest_visited_before", length = 10)
    private VisitedBefore guestVisitedBefore;

    @Column(name = "guest_blood_type", length = 10)
    private String guestBloodType;

    /** As the guest typed it. Not checked and not linked to a patient record. */
    @Column(name = "guest_patient_id_provided", length = 50)
    private String guestPatientIdProvided;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "doctor_profile_id", nullable = false)
    private DoctorProfile doctorProfile;

    @Column(name = "appointment_date", nullable = false)
    private LocalDate date;

    @Column(name = "appointment_time", nullable = false)
    private LocalTime time;

    /** The slot length when it was booked. The doctor's schedule may have another one by now. */
    @Column(name = "duration_minutes", nullable = false)
    private Integer durationMinutes;

    @Enumerated(EnumType.STRING)
    @Column(name = "type", nullable = false, length = 30)
    private AppointmentType type;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Column(name = "additional_notes", columnDefinition = "TEXT")
    private String additionalNotes;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AppointmentStatus status = AppointmentStatus.PENDING;

    @Enumerated(EnumType.STRING)
    @Column(name = "source", nullable = false, length = 30)
    private AppointmentSource source;

    @Enumerated(EnumType.STRING)
    @Column(name = "cancellation_reason", length = 30)
    private CancellationReason cancellationReason;

    @Column(name = "cancellation_note", length = 500)
    private String cancellationNote;

    @Column(name = "cancelled_at")
    private LocalDateTime cancelledAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "cancelled_by_id")
    private User cancelledBy;

    /** How many times it was moved. Read from the history, not stored here. */
    @Formula("(select count(*) from appointment_reschedules r where r.appointment_id = id)")
    private int rescheduleCount;
}
