package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.AdmissionPriority;
import com.shervin_hms_project.hms.enums.AdmissionRequestStatus;
import com.shervin_hms_project.hms.enums.LevelOfCare;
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

import java.time.LocalDateTime;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "admission_requests")
public class AdmissionRequest extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false)
    private Patient patient;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requesting_doctor_id", nullable = false)
    private DoctorProfile requestingDoctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "department_id", nullable = false)
    private Department department;

    @Column(name = "reason", columnDefinition = "TEXT")
    private String reason;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private AdmissionPriority priority = AdmissionPriority.NORMAL;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 30)
    private AdmissionRequestStatus status = AdmissionRequestStatus.REQUESTED;

    @Builder.Default
    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt = LocalDateTime.now();

    @Column(name = "decided_at")
    private LocalDateTime decidedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "decided_by_id")
    private User decidedBy;

    @Column(name = "provisional_diagnosis", columnDefinition = "TEXT")
    private String provisionalDiagnosis;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "requested_ward_id")
    private Ward requestedWard;

    @Enumerated(EnumType.STRING)
    @Column(name = "level_of_care", length = 30)
    private LevelOfCare levelOfCare;

    @Column(name = "instructions", columnDefinition = "TEXT")
    private String instructions;

    @Column(name = "cancel_reason", length = 500)
    private String cancelReason;

    /** Held for this request until the patient is admitted. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "reserved_bed_id")
    private Bed reservedBed;
}
