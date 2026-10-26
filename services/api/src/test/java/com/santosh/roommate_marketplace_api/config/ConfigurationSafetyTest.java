package com.santosh.roommate_marketplace_api.config;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.PropertySource;
import org.springframework.core.io.ClassPathResource;

import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.List;
import java.util.Properties;

import static org.assertj.core.api.Assertions.assertThat;

class ConfigurationSafetyTest {

    @Test
    void defaultConfigurationDoesNotActivateDevelopmentOrMutateSchemas() throws IOException {
        Properties properties = new Properties();
        try (var input = Files.newInputStream(Path.of("src/main/resources/application.properties"))) {
            properties.load(input);
        }

        assertThat(properties).doesNotContainKey("spring.profiles.active");
        assertThat(properties.getProperty("spring.jpa.hibernate.ddl-auto")).isEqualTo("validate");
        assertThat(properties.getProperty("spring.jpa.show-sql")).isEqualTo("false");
        assertThat(properties.getProperty("springdoc.api-docs.enabled")).isEqualTo("false");
        assertThat(properties.getProperty("springdoc.swagger-ui.enabled")).isEqualTo("false");
    }

    @Test
    void developmentConfigurationRequiresSecretsAndDefaultsToValidation() throws IOException {
        List<PropertySource<?>> sources = new YamlPropertySourceLoader().load(
                "development", new ClassPathResource("application-dev.yml"));

        assertThat(property(sources, "spring.jpa.hibernate.ddl-auto"))
                .isEqualTo("${JPA_DDL_AUTO:validate}");
        assertThat(property(sources, "spring.jpa.show-sql"))
                .isEqualTo("${JPA_SHOW_SQL:false}");
        assertThat(property(sources, "jwt.secret")).isEqualTo("${JWT_SECRET}");
        assertThat(property(sources, "springdoc.api-docs.enabled")).isEqualTo(true);
        assertThat(property(sources, "springdoc.swagger-ui.enabled")).isEqualTo(true);
    }

    private Object property(List<PropertySource<?>> sources, String name) {
        return sources.stream()
                .map(source -> source.getProperty(name))
                .filter(value -> value != null)
                .findFirst()
                .orElse(null);
    }
}
