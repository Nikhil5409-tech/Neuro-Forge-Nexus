package com.neuroforge.milestone2.config;

import com.zaxxer.hikari.HikariDataSource;
import org.flywaydb.core.api.configuration.FluentConfiguration;
import org.springframework.boot.autoconfigure.flyway.FlywayConfigurationCustomizer;
import org.springframework.boot.autoconfigure.flyway.FlywayProperties;
import org.springframework.boot.autoconfigure.jdbc.DataSourceProperties;
import org.springframework.core.env.Environment;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;
import org.springframework.context.annotation.Primary;
import org.springframework.boot.context.properties.EnableConfigurationProperties;

import javax.sql.DataSource;

@Configuration(proxyBeanMethods = false)
@EnableConfigurationProperties(FlywayProperties.class)
public class DatabaseIsolationConfiguration {
    @Bean
    @Primary
    DataSource milestone2DataSource(
            DataSourceProperties properties,
            FlywayProperties flywayProperties,
            Environment environment
    ) {
        DatabaseIsolationGuard.validate(properties.getUrl(), properties.getUsername());
        DatabaseIsolationGuard.validateHibernateConfiguration(
                environment.getProperty("spring.jpa.properties.hibernate.default_schema")
        );
        DatabaseIsolationGuard.validateFlywayConfiguration(
                flywayProperties.getUrl(),
                flywayProperties.getUser(),
                flywayProperties.getPassword(),
                flywayProperties.getDefaultSchema(),
                flywayProperties.getSchemas(),
                flywayProperties.getLocations(),
                flywayProperties.getInitSqls()
        );
        return properties.initializeDataSourceBuilder()
                .type(HikariDataSource.class)
                .build();
    }

    @Bean
    FlywayConfigurationCustomizer flywayUsesValidatedDataSource(DataSource dataSource) {
        return (FluentConfiguration configuration) -> configuration.dataSource(dataSource);
    }
}
