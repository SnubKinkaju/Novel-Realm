package com.novelrealm.module.notification.device;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.when;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.concurrent.Callable;
import java.util.concurrent.CountDownLatch;
import java.util.concurrent.ExecutorService;
import java.util.concurrent.Executors;
import java.util.concurrent.Future;
import java.util.concurrent.TimeUnit;
import java.util.stream.IntStream;

import javax.sql.DataSource;

import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.directory.UserDirectoryService;

/**
 * Registrations that commit, each in a transaction of its own as in production: the test runs outside the rolled-back
 * transaction of a {@code @DataJpaTest}, and removes the account it created.
 */
@DataJpaTest
@Import({PostgresContainerConfiguration.class, PushDeviceService.class})
@Transactional(propagation = Propagation.NOT_SUPPORTED)
class PushDeviceServiceConcurrencyTest {

    private static final String EMAIL = "racer@probe.test";
    private static final String TOKEN = "token-of-a-first-registration";
    private static final int ATTEMPTS = 8;

    @Autowired
    private PushDeviceService devices;

    @Autowired
    private DataSource dataSource;

    @MockitoBean
    private UserDirectoryService userDirectory;

    private long userId;

    @BeforeEach
    void createAccount() throws SQLException {
        userId = queryLong("""
                INSERT INTO users (pseudo, email, provider, created_at, updated_at)
                VALUES ('racer', ?, 'LOCAL', now(), now()) RETURNING id
                """, EMAIL);
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(userId);
    }

    @AfterEach
    void removeAccount() throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement("DELETE FROM users WHERE email = ?")) {
            statement.setString(1, EMAIL);
            statement.executeUpdate();
        }
    }

    @Test
    void firstRegistrationsOfOneTokenAtOnceKeepOneDevice() throws Exception {
        ExecutorService pool = Executors.newFixedThreadPool(ATTEMPTS);
        CountDownLatch start = new CountDownLatch(1);
        Callable<Void> register = () -> {
            start.await();
            devices.register(EMAIL, new PushDeviceRequest(TOKEN, true, true, true, true, "1.5.0"));

            return null;
        };

        try {
            List<Future<Void>> attempts = IntStream.range(0, ATTEMPTS).mapToObj(attempt -> pool.submit(register))
                    .toList();
            start.countDown();

            for (Future<Void> attempt : attempts) {
                attempt.get(30, TimeUnit.SECONDS);
            }
        } finally {
            pool.shutdownNow();
        }

        assertThat(queryLong("SELECT count(*) FROM push_device WHERE token = ?", TOKEN)).isEqualTo(1);
    }

    private long queryLong(String sql, String parameter) throws SQLException {
        try (Connection connection = dataSource.getConnection();
                PreparedStatement statement = connection.prepareStatement(sql)) {
            statement.setString(1, parameter);

            try (ResultSet result = statement.executeQuery()) {
                result.next();

                return result.getLong(1);
            }
        }
    }
}
