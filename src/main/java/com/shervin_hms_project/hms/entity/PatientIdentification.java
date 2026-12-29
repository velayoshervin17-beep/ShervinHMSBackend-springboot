package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import com.shervin_hms_project.hms.enums.PatientIdType;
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
import java.util.UUID;

/** One ID of a patient. Slot 1 is the main ID; 2 and 3 are optional. */
@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "patient_identifications")
public class PatientIdentification extends Auditable {

    public static final short MAIN_SLOT = 1;

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @ManyToOne(fetch = FetchType.LAZY, optional = false)
    @JoinColumn(name = "patient_id", nullable = false, updatable = false)
    private Patient patient;

    @Column(name = "slot", nullable = false, updatable = false)
    private Short slot;

    @Enumerated(EnumType.STRING)
    @Column(name = "id_type", nullable = false, length = 30)
    private PatientIdType type;

    /** Without spaces and hyphens. Only the last 4 characters leave the server, except when the full number is asked for. */
    @Column(name = "id_number", nullable = false, length = 30)
    private String number;

    /** The picture of the front, if there is one. */
    @Column(name = "document_id")
    private UUID documentId;

    @Column(name = "consented_at")
    private LocalDateTime consentedAt;

    @ManyToOne(fetch = FetchType.LAZY)
    @JoinColumn(name = "consent_recorded_by_id")
    private User consentRecordedBy;
}
