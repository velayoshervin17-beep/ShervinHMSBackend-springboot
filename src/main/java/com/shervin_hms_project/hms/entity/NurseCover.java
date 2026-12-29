package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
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

/** A nurse who takes a patient for one shift, instead of the assigned nurse or when nobody is assigned. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "nurse_covers")
public class NurseCover extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "admission_id", nullable = false)
    private Admission admission;

    /** The assignment it stands in for, or null when nobody was assigned. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "assignment_id")
    private NurseAssignment assignment;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nurse_profile_id", nullable = false)
    private NurseProfile nurseProfile;

    @Column(name = "cover_date", nullable = false)
    private LocalDate date;

    @Column(name = "shift", nullable = false, length = 2)
    private String shift;

    /** The absence that made it necessary. Cancelling that absence also ends the cover. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "absence_id")
    private StaffAbsence absence;

    @Builder.Default
    @Column(name = "active", nullable = false)
    private Boolean active = true;
}
