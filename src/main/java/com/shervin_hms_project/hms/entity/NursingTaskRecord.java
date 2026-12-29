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

import java.time.LocalDateTime;

/** One time a nursing task was done, or could not be done, and who recorded it. Records are added, never edited. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "nursing_task_records")
public class NursingTaskRecord extends Auditable {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "nursing_task_id", nullable = false)
    private NursingTask nursingTask;

    @Column(name = "due_at", nullable = false)
    private LocalDateTime dueAt;

    @Column(name = "done", nullable = false)
    private Boolean done;

    @Column(name = "notes", columnDefinition = "TEXT")
    private String notes;

    /** When the nurse did it. Null when it was not done, and for records from before this was asked. */
    @Column(name = "performed_at")
    private LocalDateTime performedAt;

    /** When it was entered. */
    @Column(name = "recorded_at", nullable = false)
    private LocalDateTime recordedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "recorded_by_id")
    private User recordedBy;

    /** Who did it, or was going to, when someone else entered it. Null when recordedBy did it. */
    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "nurse_profile_id")
    private NurseProfile nurseProfile;
}
