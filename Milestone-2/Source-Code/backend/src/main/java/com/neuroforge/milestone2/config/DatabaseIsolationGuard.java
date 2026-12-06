package com.neuroforge.milestone2.config;

import java.net.URI;
import java.net.URLDecoder;
import java.nio.charset.StandardCharsets;
import java.util.List;
import java.util.Locale;

public final class DatabaseIsolationGuard {
    public static final String REQUIRED_DATABASE = "neuroforge";
    public static final String REQUIRED_SCHEMA = "milestone2";
    public static final String REQUIRED_USERNAME = "neuroforge_m2";

    private DatabaseIsolationGuard() {
    }

    public static void validate(String jdbcUrl, String username) {
        if (jdbcUrl == null || !jdbcUrl.startsWith("jdbc:postgresql://")) {
            throw new IllegalStateException("M2_DB_URL must be a PostgreSQL JDBC URL for the shared neuroforge database.");
        }
        if (!REQUIRED_USERNAME.equals(username)) {
            throw new IllegalStateException("M2_DB_USERNAME must be exactly 'neuroforge_m2'.");
        }
        try {
            URI uri = URI.create(jdbcUrl.substring("jdbc:".length()));
            String databaseName = uri.getPath() == null ? "" : uri.getPath().substring(1);
            if (!REQUIRED_DATABASE.equals(databaseName)) {
                throw new IllegalStateException("M2_DB_URL must target the shared neuroforge database.");
            }
            validateSchemaQuery(uri.getRawQuery());
        } catch (IllegalArgumentException exception) {
            throw new IllegalStateException("M2_DB_URL is not a valid PostgreSQL JDBC URL.", exception);
        }
    }

    public static void validateHibernateConfiguration(String defaultSchema) {
        if (!REQUIRED_SCHEMA.equals(defaultSchema)) {
            throw new IllegalStateException("Hibernate must use only the milestone2 schema.");
        }
    }

    public static void validateFlywayConfiguration(
            String url,
            String username,
            String password,
            String defaultSchema,
            List<String> schemas,
            List<String> locations,
            List<String> initSql
    ) {
        if (url != null || username != null || password != null) {
            throw new IllegalStateException(
                    "Flyway must use the validated Milestone 2 datasource; independent Flyway credentials or URL are forbidden."
            );
        }
        if (!REQUIRED_SCHEMA.equals(defaultSchema)
                || schemas == null
                || schemas.size() != 1
                || !REQUIRED_SCHEMA.equals(schemas.get(0))) {
            throw new IllegalStateException("Flyway must use only the milestone2 schema.");
        }
        if (locations == null || locations.size() != 1 || !"classpath:db/migration".equals(locations.get(0))) {
            throw new IllegalStateException("Flyway must use only the packaged Milestone 2 migrations.");
        }
        if (initSql != null && !initSql.isEmpty()) {
            throw new IllegalStateException("Flyway initialization SQL is not permitted.");
        }
    }

    private static void validateSchemaQuery(String query) {
        if (query == null || query.isBlank()) return;
        for (String parameter : query.split("&")) {
            String[] pair = parameter.split("=", 2);
            String name = URLDecoder.decode(pair[0], StandardCharsets.UTF_8).toLowerCase(Locale.ROOT);
            String value = pair.length == 1
                    ? ""
                    : URLDecoder.decode(pair[1], StandardCharsets.UTF_8);
            if (name.equals("options") || name.equals("search_path") || name.equals("searchpath")) {
                throw new IllegalStateException("M2_DB_URL cannot override the PostgreSQL schema search path.");
            }
            if (name.equals("currentschema") && !REQUIRED_SCHEMA.equals(value)) {
                throw new IllegalStateException("M2_DB_URL must use only the milestone2 schema.");
            }
        }
    }
}
