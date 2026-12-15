package com.novelrealm;

import org.springframework.boot.test.context.TestConfiguration;
import org.springframework.context.annotation.Bean;
import org.springframework.test.context.DynamicPropertyRegistrar;
import org.testcontainers.postgresql.PostgreSQLContainer;
import org.testcontainers.utility.MountableFile;

/**
 * The PostgreSQL of the tests: the image of docker-compose.yml, created from db/init like the development database.
 * Import it with {@code @Import(PostgresContainerConfiguration.class)} on a {@code @SpringBootTest} or a
 * {@code @DataJpaTest}.
 */
@TestConfiguration(proxyBeanMethods = false)
public class PostgresContainerConfiguration {

    private static final String IMAGE = "postgres:18.7";
    private static final String SCHEMA = "../../db/init/01_init.sql";
    private static final String INIT_DIRECTORY = "/docker-entrypoint-initdb.d/01_init.sql";

    // Every test context gets this one container: a context of its own would start a new database for each slice.
    private static final PostgreSQLContainer CONTAINER = new PostgreSQLContainer(IMAGE)
            .withCopyFileToContainer(MountableFile.forHostPath(SCHEMA), INIT_DIRECTORY);

    /**
     * Points the context at the shared container. The container is not a bean on purpose: Spring Boot stops a container
     * bean when its context closes, and the context cache closes the least recently used context once it is full (its
     * size is in src/test/resources/spring.properties), which would stop the database under every other context.
     * Testcontainers removes it when the test JVM exits.
     */
    @Bean
    DynamicPropertyRegistrar postgresProperties() {
        startOnce();
        return registry -> {
            registry.add("spring.datasource.url", CONTAINER::getJdbcUrl);
            registry.add("spring.datasource.username", CONTAINER::getUsername);
            registry.add("spring.datasource.password", CONTAINER::getPassword);
        };
    }

    private static synchronized void startOnce() {
        if (!CONTAINER.isRunning()) {
            CONTAINER.start();
        }
    }
}
