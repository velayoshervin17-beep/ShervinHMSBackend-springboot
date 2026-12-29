package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.NursingTaskPriority;
import com.shervin_hms_project.hms.enums.NursingTaskStatus;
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
import java.time.LocalDate;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

import java.time.LocalDateTime;

/** Something nurses do for an admission, once or again and again. dueAt is the next time; see NursingTaskOpenTime for the ones that passed. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "nursing_tasks")
public class NursingTask extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admission_id", nullable = false)
    private Admission admission;

    /** The order it comes from. Null when a nurse or supervisor added it. */
    @OneToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "treatment_plan_item_id")
    private TreatmentPlanItem treatmentPlanItem;

    @Column(name = "task", nullable = false, length = 500)
    private String task;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "frequency", nullable = false, length = 100)
    private String frequency;

    /** Null when it is done only once. */
    @Column(name = "repeat_hours")
    private Integer repeatHours;

    @Column(name = "ends_on")
    private LocalDate endsOn;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "priority", nullable = false, length = 20)
    private NursingTaskPriority priority = NursingTaskPriority.ROUTINE;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NursingTaskStatus status = NursingTaskStatus.ACTIVE;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** Why it was put on hold or discontinued. */
    @Column(name = "status_reason", length = 500)
    private String statusReason;
}
