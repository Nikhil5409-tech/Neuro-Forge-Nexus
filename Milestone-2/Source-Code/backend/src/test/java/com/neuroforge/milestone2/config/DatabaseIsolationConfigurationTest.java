package com.neuroforge.milestone2.config;

import com.zaxxer.hikari.HikariDataSource;
import org.junit.jupiter.api.Test;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.boot.autoconfigure.flyway.FlywayProperties;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.test.context.runner.ApplicationContextRunner;
import org.springframework.context.annotation.Configuration;

import static org.junit.jupiter.api.Assertions.assertEquals;
import static org.junit.jupiter.api.Assertions.assertFalse;
import static org.junit.jupiter.api.Assertions.assertNotNull;

class DatabaseIsolationConfigurationTest {
    private static final String JDBC_URL =
            "jdbc:postgresql://localhost:5432/neuroforge?currentSchema=milestone2";

    private final ApplicationContextRunner contextRunner = new ApplicationContextRunner()
            .withUserConfiguration(DatabaseIsolationConfiguration.class, DataSourcePropertiesConfiguration.class)
            .withPropertyValues(
                    "spring.datasource.url=" + JDBC_URL,
                    "spring.datasource.username=neuroforge_m2",
                    "spring.datasource.password=test-only-password",
                    "spring.jpa.properties.hibernate.default_schema=milestone2",
                    "spring.flyway.enabled=false",
                    "spring.flyway.default-schema=milestone2",
                    "spring.flyway.schemas=milestone2",
                    "spring.flyway.locations=classpath:db/migration"
            );

    @Test
    void createsIsolatedDataSourceWhenFlywayIsDisabledWithoutConnecting() {
        contextRunner.run(context -> {
            FlywayProperties flywayProperties = context.getBean(FlywayProperties.class);
            assertFalse(flywayProperties.isEnabled());
            assertNotNull(context.getBean(FlywayConfigurationCustomizer.class));

            HikariDataSource dataSource = (HikariDataSource) context.getBean(javax.sql.DataSource.class);
            assertEquals(JDBC_URL, dataSource.getJdbcUrl());
            assertEquals("neuroforge_m2", dataSource.getUsername());
        });
    }

    @Configuration(proxyBeanMethods = false)
    @EnableConfigurationProperties(DataSourceProperties.class)
    static class DataSourcePropertiesConfiguration {
    }
}
