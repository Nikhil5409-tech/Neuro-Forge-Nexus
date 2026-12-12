package com.neuroforge.nexus;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.util.List;

import static org.assertj.core.api.Assertions.assertThat;

class DatabaseConfigurationTest {
    private PropertySource<?> applicationProperties() throws IOException {
        List<PropertySource<?>> propertySources = new YamlPropertySourceLoader()
                .load("application", new ClassPathResource("application.yml"));
        return propertySources.get(0);
    }

    @Test
    void pinsDatasourceAndFlywayToTheUnifiedDatabaseSchema() throws IOException {
        PropertySource<?> properties = applicationProperties();

        assertThat(properties.getProperty("spring.datasource.url"))
                .isEqualTo("jdbc:postgresql://${DB_HOST:localhost}:${DB_PORT:5432}/${DB_NAME:neuroforge}");
        assertThat(properties.getProperty("spring.datasource.username")).isEqualTo("${DB_USERNAME}");
        assertThat(properties.getProperty("spring.datasource.password")).isEqualTo("${DB_PASSWORD}");
        assertThat(properties.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(properties.getProperty("spring.jpa.properties.hibernate.default_schema"))
                .isEqualTo("neuroforge_unified");
        assertThat(properties.getProperty("spring.flyway.schemas")).isEqualTo("neuroforge_unified");
        assertThat(properties.getProperty("spring.flyway.default-schema")).isEqualTo("neuroforge_unified");
        assertThat(properties.getProperty("spring.flyway.locations"))
                .isEqualTo("filesystem:${NEUROFORGE_MIGRATIONS_DIR:../database/migrations}");
    }

    @Test
    void flywayDoesNotConfigureAnIndependentDatasourceOrEnableClean() throws IOException {
        PropertySource<?> properties = applicationProperties();

        assertThat(properties.getProperty("spring.flyway.url")).isNull();
        assertThat(properties.getProperty("spring.flyway.user")).isNull();
        assertThat(properties.getProperty("spring.flyway.password")).isNull();
        assertThat(properties.getProperty("spring.flyway.clean-disabled")).isEqualTo(true);
    }
}
