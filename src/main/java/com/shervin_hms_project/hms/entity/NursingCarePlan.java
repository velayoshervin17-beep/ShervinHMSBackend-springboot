package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.NursingCarePlanStatus;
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

import java.time.LocalDate;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "nursing_care_plans")
public class NursingCarePlan extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admission_id", nullable = false)
    private Admission admission;

    @Column(name = "care_need", nullable = false, length = 255)
    private String careNeed;

    @Column(name = "goal", columnDefinition = "TEXT")
    private String goal;

    @Column(name = "intervention", nullable = false, columnDefinition = "TEXT")
    private String intervention;

    @Column(name = "frequency", length = 100)
    private String frequency;

    @Column(name = "assigned_to", length = 150)
    private String assignedTo;

    @Column(name = "start_date", nullable = false)
    private LocalDate startDate;

    @Column(name = "review_date")
    private LocalDate reviewDate;

    @Builder.Default
    @Enumerated(EnumType.STRING)
    @Column(name = "status", nullable = false, length = 20)
    private NursingCarePlanStatus status = NursingCarePlanStatus.ACTIVE;
}
