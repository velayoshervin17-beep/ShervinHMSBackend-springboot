package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.DischargeStatus;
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
import jakarta.persistence.OneToOne;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDate;
import java.time.LocalDateTime;

/** Doctor's discharge request plus the checklist admission staff finish before approving it. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "discharges")
public class Discharge extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @OneToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admission_id", nullable = false, unique = true)
    private Admission admission;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requesting_doctor_id", nullable = false)
    private DoctorProfile requestingDoctor;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "requested_by_id", nullable = false)
    private User requestedBy;

    @Column(name = "requested_at", nullable = false)
    private LocalDateTime requestedAt;

    @Column(name = "diagnosis", nullable = false, columnDefinition = "TEXT")
    private String diagnosis;

    @Column(name = "instructions", nullable = false, columnDefinition = "TEXT")
    private String instructions;

    @Column(name = "follow_up", columnDefinition = "TEXT")
    private String followUp;

    @Column(name = "medication_instructions", columnDefinition = "TEXT")
    private String medicationInstructions;

    @Column(name = "discharge_date", nullable = false)
    private LocalDate dischargeDate;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private DischargeStatus status = DischargeStatus.REQUESTED;

    @Builder.Default
    @Column(name = "summary_done", nullable = false)
    private Boolean summaryDone = false;

    @Builder.Default
    @Column(name = "reconciliation_done", nullable = false)
    private Boolean reconciliationDone = false;

    @Builder.Default
    @Column(name = "instructions_done", nullable = false)
    private Boolean instructionsDone = false;

    @Builder.Default
    @Column(name = "follow_up_done", nullable = false)
    private Boolean followUpDone = false;

    @Builder.Default
    @Column(name = "clearance_done", nullable = false)
    private Boolean clearanceDone = false;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "approved_by_id")
    private User approvedBy;

    @Column(name = "approved_at")
    private LocalDateTime approvedAt;

    public boolean isChecklistComplete() {
        return Boolean.TRUE.equals(summaryDone)
                && Boolean.TRUE.equals(reconciliationDone)
                && Boolean.TRUE.equals(instructionsDone)
                && Boolean.TRUE.equals(followUpDone)
                && Boolean.TRUE.equals(clearanceDone);
    }
}
