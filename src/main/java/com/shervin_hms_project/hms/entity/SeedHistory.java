package com.shervin_hms_project.hms.entity;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.Table;
import lombok.Getter;
import lombok.NoArgsConstructor;

import java.time.LocalDateTime;

/** One row for each seeder that has run on this database. */
@Entity
@Table(name = "seed_history")
@Getter
@NoArgsConstructor
public class SeedHistory {

    @Id
    @Column(length = 50)
    private String seeder;

    @Column(name = "created_at", nullable = false, updatable = false)
    private LocalDateTime createdAt;

    public SeedHistory(String seeder) {
        this.seeder = seeder;
    }

    @PrePersist
    void onCreate() {
        createdAt = LocalDateTime.now();
    }
}
