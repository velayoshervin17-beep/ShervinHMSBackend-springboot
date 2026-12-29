package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.AppointmentNumberSequence;
import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.util.Optional;

public interface AppointmentNumberSequenceRepository extends JpaRepository<AppointmentNumberSequence, Integer> {

    @Modifying
    @Query(value = """
            INSERT INTO appointment_number_sequences (year, next_value, created_at, updated_at)
            VALUES (:year, 1, CURRENT_TIMESTAMP, CURRENT_TIMESTAMP)
            ON CONFLICT (year) DO NOTHING
            """, nativeQuery = true)
    int ensureYear(@Param("year") int year);

    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select s from AppointmentNumberSequence s where s.year = :year")
    Optional<AppointmentNumberSequence> findByYearForUpdate(@Param("year") int year);
}
