package com.shervin_hms_project.hms.config;

import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.autoconfigure.condition.ConditionalOnExpression;
import org.springframework.boot.flyway.autoconfigure.FlywayDataSource;
import org.springframework.boot.jdbc.DataSourceBuilder;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

import javax.sql.DataSource;

/**
 * When FLYWAY_DB_URL is set, Flyway runs migrations over Neon's direct (unpooled) connection
 * while the application uses the pooled connection string from DB_URL. When it is blank,
 * Spring Boot's default Flyway behaviour (using the application DataSource) applies.
 */
@Configuration
@ConditionalOnExpression("T(org.springframework.util.StringUtils).hasText('${FLYWAY_DB_URL:}')")
public class NeonFlywayDataSourceConfig {

    @Bean
    @FlywayDataSource
    DataSource flywayDataSource(
            @Value("${app.flyway.url}") String url,
            @Value("${spring.datasource.username}") String username,
            @Value("${spring.datasource.password}") String password,
            @Value("${spring.datasource.driver-class-name}") String driverClassName) {
        return DataSourceBuilder.create()
                .type(org.springframework.jdbc.datasource.SimpleDriverDataSource.class)
                .url(url)
                .username(username)
                .password(password)
                .driverClassName(driverClassName)
                .build();
    }
}
