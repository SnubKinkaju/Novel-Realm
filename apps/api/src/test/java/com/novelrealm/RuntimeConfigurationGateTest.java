package com.novelrealm;

import static org.assertj.core.api.Assertions.assertThat;

import java.io.IOException;

import org.junit.jupiter.api.Test;
import org.springframework.boot.env.YamlPropertySourceLoader;
import org.springframework.core.env.MutablePropertySources;
import org.springframework.core.env.PropertySource;
import org.springframework.core.env.StandardEnvironment;
import org.springframework.core.io.ClassPathResource;

/**
 * The settings of application.yml that the load test of 2026-12-06 measured, read from the file as production runs
 * it, without a profile: the test configuration of the other tests would hide them. The variables of the environment
 * are left out, so that a machine's own value cannot change the default the file declares.
 */
class RuntimeConfigurationGateTest {

    private static final String SQL_LOGGER = "logging.level[org.hibernate.SQL]";
    private static final String FORMAT_SQL = "spring.jpa.properties.hibernate[format_sql]";

    @Test
    void productionLogsNoSqlStatementAndTheDevelopmentProfileLogsThemFormatted() throws IOException {
        StandardEnvironment production = environment("application.yml");
        StandardEnvironment development = environment("application-dev.yml", "application.yml");

        assertThat(production.getProperty(SQL_LOGGER)).isNull();
        assertThat(production.getProperty(FORMAT_SQL)).isNull();
        assertThat(development.getProperty(SQL_LOGGER)).isEqualToIgnoringCase("debug");
        assertThat(development.getProperty(FORMAT_SQL, Boolean.class)).isTrue();
    }

    @Test
    void tomcatHoldsTwentyThousandConnectionsWithTenDatabaseConnectionsAndPlatformThreads() throws IOException {
        StandardEnvironment production = environment("application.yml");

        assertThat(production.getProperty("server.tomcat.max-connections", Integer.class)).isEqualTo(20_000);
        assertThat(production.getProperty("spring.datasource.hikari.maximum-pool-size", Integer.class)).isEqualTo(10);
        assertThat(production.getProperty("spring.threads.virtual.enabled", Boolean.class)).isFalse();
    }

    /** The files in order of precedence, the first winning, as a profile's file wins over the base. */
    private static StandardEnvironment environment(String... files) throws IOException {
        var environment = new StandardEnvironment();
        MutablePropertySources sources = environment.getPropertySources();
        sources.remove(StandardEnvironment.SYSTEM_ENVIRONMENT_PROPERTY_SOURCE_NAME);
        sources.remove(StandardEnvironment.SYSTEM_PROPERTIES_PROPERTY_SOURCE_NAME);

        for (String file : files) {
            for (PropertySource<?> source : new YamlPropertySourceLoader().load(file, new ClassPathResource(file))) {
                sources.addLast(source);
            }
        }

        return environment;
    }
}
