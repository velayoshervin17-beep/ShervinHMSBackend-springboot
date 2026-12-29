package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.repository.SeedHistoryRepository;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.test.context.SpringBootTest;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.transaction.support.TransactionTemplate;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertTrue;

/** Runs the real SQL file. Everything it adds is rolled back after each test. */
@SpringBootTest
@Transactional
class SampleHospitalSeederTest {

    @Autowired private SeedHistoryRepository seedHistoryRepository;
    @Autowired private JdbcTemplate jdbc;
    @Autowired private TransactionTemplate transaction;
    @Autowired private PasswordEncoder passwordEncoder;

    private SampleHospitalSeeder seeder;

    @BeforeEach
    void setUp() {
        seeder = new SampleHospitalSeeder(seedHistoryRepository, jdbc, transaction);
        jdbc.update("delete from seed_history where seeder = 'SAMPLE_HOSPITAL'");
    }

    @Test
    void addsTheSampleHospitalOnce() {
        int before = count("patients");

        seeder.run();
        seeder.run();

        assertEquals(before + 120, count("patients"));
        assertEquals(1, count("seed_history where seeder = 'SAMPLE_HOSPITAL'"));
        assertTrue(count("appointments where appointment_date > current_date and status in ('PENDING', 'CONFIRMED')") > 100);
        assertTrue(count("nursing_tasks where status = 'ACTIVE'") > 100);
    }

    @Test
    void sampleAccountsMustChooseTheirOwnPassword() {
        seeder.run();

        assertEquals(62, count("users where email like '%@sample.hms.local'"));
        assertEquals(0, count("users where email like '%@sample.hms.local' and not must_change_password"));
        String hash = jdbc.queryForObject("select password_hash from users where email = 'nurse01@sample.hms.local'", String.class);
        assertTrue(passwordEncoder.matches("password@123", hash));
    }

    @Test
    void inpatientsAreInOpenWardsWithNursesOfThatWard() {
        seeder.run();

        assertEquals(0, count("""
                nurse_assignments a
                  join admissions ad on ad.id = a.admission_id
                  join nurse_schedules s on s.nurse_profile_id = a.nurse_profile_id and s.ends_on is null
                  join nurse_profiles n on n.id = a.nurse_profile_id
                 where a.active and n.license_no like 'SAMPLE-NUR-%' and s.ward_id <> ad.ward_id"""));
        assertEquals(0, count("admissions ad join beds b on b.id = ad.bed_id where ad.status = 'ADMITTED' and ad.admission_no not like 'ADM-____-%'"));
        assertEquals(0, count("admissions ad join beds b on b.id = ad.bed_id where ad.status = 'ADMITTED' and b.status <> 'AVAILABLE'"));
    }

    private int count(String from) {
        return jdbc.queryForObject("select count(*) from " + from, Integer.class);
    }
}
