package com.novelrealm.module.ingestion.sync;

import java.sql.Connection;
import java.sql.PreparedStatement;
import java.sql.ResultSet;
import java.sql.SQLException;

import javax.sql.DataSource;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;

/**
 * The lock that keeps two ingestion runs apart, across every instance of the API: a PostgreSQL advisory lock
 * ({@code pg_try_advisory_lock}). It is best-effort, not a queue: a run that finds it held is skipped. The lock belongs
 * to a session: taking it, running and releasing it share one connection, held apart from the JPA transactions for the
 * length of the action.
 */
@Service
class IngestionLockService {

    private static final Logger log = LoggerFactory.getLogger(IngestionLockService.class);

    /** Any stable key works, as long as no other lock of the database uses it: these are the bytes of "NOVELSYN". */
    private static final long INGESTION_SYNC_KEY = 0x4E4F56454C53594EL;

    private static final String TRY_LOCK = "SELECT pg_try_advisory_lock(?)";
    private static final String UNLOCK = "SELECT pg_advisory_unlock(?)";

    private final DataSource dataSource;

    IngestionLockService(DataSource dataSource) {
        this.dataSource = dataSource;
    }

    /**
     * Runs the action when no other run holds the lock.
     *
     * @return false when the action was skipped, the lock being held or out of reach
     */
    boolean runIfFree(Runnable action) {
        try (Connection connection = dataSource.getConnection()) {
            if (!tryLock(connection)) {
                log.info("Ingestion already running elsewhere (lock {} held): run skipped.", INGESTION_SYNC_KEY);

                return false;
            }

            try {
                action.run();

                return true;
            } finally {
                unlock(connection);
            }
        } catch (SQLException ex) {
            log.error("Ingestion lock out of reach ({}): run skipped.", ex.getMessage(), ex);

            return false;
        }
    }

    private static boolean tryLock(Connection connection) throws SQLException {
        try (PreparedStatement statement = connection.prepareStatement(TRY_LOCK)) {
            statement.setLong(1, INGESTION_SYNC_KEY);

            try (ResultSet result = statement.executeQuery()) {
                return result.next() && result.getBoolean(1);
            }
        }
    }

    // A failed release is only logged: the connection closes right after, and PostgreSQL releases the session locks
    // with it.
    private static void unlock(Connection connection) {
        try (PreparedStatement statement = connection.prepareStatement(UNLOCK)) {
            statement.setLong(1, INGESTION_SYNC_KEY);
            statement.execute();
        } catch (SQLException ex) {
            log.warn("Could not release lock {} ({}): released when the session closes.",
                    INGESTION_SYNC_KEY, ex.getMessage());
        }
    }
}
