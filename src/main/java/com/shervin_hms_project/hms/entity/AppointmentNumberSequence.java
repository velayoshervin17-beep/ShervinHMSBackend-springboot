package com.shervin_hms_project.hms.entity;

import com.shervin_hms_project.hms.entity.base.Auditable;
import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.Table;
import lombok.AllArgsConstructor;
import lombok.Builder;
import lombok.Getter;
import lombok.NoArgsConstructor;
import lombok.Setter;

@Getter
@Setter
@Builder
@NoArgsConstructor
@AllArgsConstructor
@Entity
@Table(name = "appointment_number_sequences")
public class AppointmentNumberSequence extends Auditable {

    @Id
    @Column(name = "year")
    private Integer year;

    @Builder.Default
    @Column(name = "next_value", nullable = false)
    private Integer nextValue = 1;
}
