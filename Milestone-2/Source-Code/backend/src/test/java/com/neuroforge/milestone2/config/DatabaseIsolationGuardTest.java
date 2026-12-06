package com.neuroforge.milestone2.config;

import org.junit.jupiter.api.Test;

import java.util.List;

import static org.junit.jupiter.api.Assertions.assertDoesNotThrow;
import static org.junit.jupiter.api.Assertions.assertThrows;

class DatabaseIsolationGuardTest {
    @Test
    void acceptsTheSharedDatabaseForMilestoneTwo() {
        assertDoesNotThrow(() ->
                DatabaseIsolationGuard.validate(
                        "jdbc:postgresql://localhost:5432/neuroforge?currentSchema=milestone2", "neuroforge_m2"));
    }

    @Test
    void acceptsOnlyTheRequiredDatabaseUsername() {
        String jdbcUrl = "jdbc:postgresql://localhost:5432/neuroforge?currentSchema=milestone2";
        assertDoesNotThrow(() -> DatabaseIsolationGuard.validate(jdbcUrl, "neuroforge_m2"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(jdbcUrl, "other_user"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(jdbcUrl, null));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(jdbcUrl, ""));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(jdbcUrl, "   "));
    }

    @Test
    void rejectsTheOldDedicatedDatabaseName() {
        assertThrows(IllegalStateException.class, () ->
                DatabaseIsolationGuard.validate("jdbc:postgresql://localhost:5432/neuroforge_milestone2", "neuroforge_m2"));
    }

    @Test
    void rejectsMissingOrNonPostgresDatabaseUrl() {
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(null, "neuroforge_m2"));
        assertThrows(IllegalStateException.class, () ->
                DatabaseIsolationGuard.validate("jdbc:h2:mem:test", "neuroforge_m2"));
    }

    @Test
    void allowsOnlyMilestoneTwoSchemaInTheDatasourceUrl() {
        assertDoesNotThrow(() -> DatabaseIsolationGuard.validate(
                "jdbc:postgresql://localhost:5432/neuroforge?currentSchema=milestone2&sslmode=require",
                "neuroforge_m2"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(
                "jdbc:postgresql://localhost:5432/neuroforge?currentSchema=public", "neuroforge_m2"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validate(
                "jdbc:postgresql://localhost:5432/neuroforge?options=-c%20search_path%3Dpublic",
                "neuroforge_m2"));
    }

    @Test
    void requiresHibernateToUseOnlyTheMilestoneTwoSchema() {
        assertDoesNotThrow(() -> DatabaseIsolationGuard.validateHibernateConfiguration("milestone2"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateHibernateConfiguration("public"));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateHibernateConfiguration(null));
    }

    @Test
    void rejectsUnsafeFlywayOverrides() {
        List<String> allowedSchemas = List.of("milestone2");
        List<String> migrationLocation = List.of("classpath:db/migration");
        assertDoesNotThrow(() -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, null, "milestone2", allowedSchemas, migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                "jdbc:postgresql://localhost:5432/neuroforge", null, null, "milestone2", allowedSchemas,
                migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, "separate-user", null, "milestone2", allowedSchemas, migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, "separate-password", "milestone2", allowedSchemas, migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, null, "public", List.of("public"), migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, null, "milestone2", List.of("milestone2", "public"), migrationLocation, List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, null, "milestone2", allowedSchemas, List.of("filesystem:/tmp/migrations"), List.of()));
        assertThrows(IllegalStateException.class, () -> DatabaseIsolationGuard.validateFlywayConfiguration(
                null, null, null, "milestone2", allowedSchemas, migrationLocation,
                List.of("SET search_path TO public")));
    }
}
