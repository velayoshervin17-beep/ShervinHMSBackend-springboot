package com.shervin_hms_project.hms.repository;

import com.shervin_hms_project.hms.entity.Patient;
import jakarta.persistence.LockModeType;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.Pageable;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

import java.time.LocalDate;
import java.util.List;
import java.util.Optional;

public interface PatientRepository extends JpaRepository<Patient, Long> {

    @Query("""
            select p from Patient p
            where lower(concat(p.firstName, ' ', p.lastName)) like :pattern
               or lower(concat(p.lastName, ' ', p.firstName)) like :pattern
               or lower(p.patientNo) like :pattern
            """)
    Page<Patient> search(@Param("pattern") String pattern, Pageable pageable);

    /** Patients with this number, name, birth date or phone. The name and phone are in the form of MatchKeys. */
    @Query(value = """
            select * from patients
            where patient_no = upper(cast(:patientNo as text))
               or match_name = cast(:name as text)
               or date_of_birth = cast(:birthDate as date)
               or match_phone = cast(:phone as text)
            """, nativeQuery = true)
    List<Patient> findPossibleMatches(
            @Param("patientNo") String patientNo,
            @Param("name") String name,
            @Param("birthDate") LocalDate birthDate,
            @Param("phone") String phone);

    /** Locks the row, so two admissions cannot take it at the same time. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select p from Patient p where p.id = :id")
    Optional<Patient> findByIdForUpdate(@Param("id") Long id);
}
