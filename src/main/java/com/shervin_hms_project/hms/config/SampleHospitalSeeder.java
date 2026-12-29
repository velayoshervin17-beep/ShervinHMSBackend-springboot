package com.shervin_hms_project.hms.config;

import com.shervin_hms_project.hms.repository.SeedHistoryRepository;
import lombok.RequiredArgsConstructor;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.CommandLineRunner;
import org.springframework.boot.autoconfigure.condition.ConditionalOnProperty;
import org.springframework.core.annotation.Order;
import org.springframework.core.io.ClassPathResource;
import org.springframework.jdbc.core.JdbcTemplate;
import org.springframework.stereotype.Component;
import org.springframework.transaction.support.TransactionTemplate;

import java.io.IOException;
import java.io.UncheckedIOException;
import java.nio.charset.StandardCharsets;

/**
 * Adds a whole sample hospital from db/seed/hospital-sample-data.sql, the same file that can be imported by hand.
 *
 * <p>It runs once per database: the file writes SAMPLE_HOSPITAL to seed_history, also when it was imported by hand, and
 * a later start skips it. Unlike {@link DemoDataSeeder} it may run on a hosted database, so it has its own setting. Its
 * accounts have a known first password that must be changed at the first sign-in.</p>
 */
@Component
@Order(5)
@ConditionalOnProperty(name = "app.seed.sample.enabled", havingValue = "true")
@RequiredArgsConstructor
public class SampleHospitalSeeder implements CommandLineRunner {

    private static final Logger log = LoggerFactory.getLogger(SampleHospitalSeeder.class);
    private static final String SEEDER = "SAMPLE_HOSPITAL";
    private static final ClassPathResource FILE = new ClassPathResource("db/seed/hospital-sample-data.sql");

    private final SeedHistoryRepository seedHistoryRepository;
    private final JdbcTemplate jdbc;
    private final TransactionTemplate transaction;

    @Override
    public void run(String... args) {
        if (seedHistoryRepository.existsById(SEEDER)) {
            log.info("The sample hospital was already added, skipping");
            return;
        }
        String sql = read();
        transaction.executeWithoutResult(status -> jdbc.execute(sql));
        log.info("The sample hospital is ready");
    }

    private static String read() {
        try {
            return FILE.getContentAsString(StandardCharsets.UTF_8);
        } catch (IOException e) {
            throw new UncheckedIOException("Cannot read " + FILE.getPath(), e);
        }
    }
}
