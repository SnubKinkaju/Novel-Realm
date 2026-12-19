package com.novelrealm.platform.storage;

import java.io.IOException;
import java.nio.file.DirectoryStream;
import java.nio.file.Files;
import java.nio.file.Path;
import java.util.Set;
import java.util.stream.Stream;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.transaction.support.TransactionSynchronization;
import org.springframework.transaction.support.TransactionSynchronizationManager;

/**
 * Runs a cleanup of the uploads once the current transaction ends one way: a file a row stops naming goes only after
 * the commit, so that a rollback keeps the file its row names again, and a file written for a row goes when the
 * transaction rolls back, since no row will ever name it. A disk error is logged and never fails a request the
 * database already committed: a file left orphaned on disk is better than a failed request.
 */
final class UploadCleanupListener implements TransactionSynchronization {

    private static final Logger log = LoggerFactory.getLogger(UploadCleanupListener.class);

    /** The hyphen keeps the files of the owner 18 apart from those of the owner 184. */
    private static final String OWNER_FILES = "u%d-*";

    private final int outcome;
    private final Runnable cleanup;

    private UploadCleanupListener(int outcome, Runnable cleanup) {
        this.outcome = outcome;
        this.cleanup = cleanup;
    }

    /** Runs the cleanup after the commit of the current transaction, or at once outside a transaction. */
    static void afterCommit(Runnable cleanup) {
        if (!TransactionSynchronizationManager.isSynchronizationActive()) {
            cleanup.run();

            return;
        }

        TransactionSynchronizationManager.registerSynchronization(new UploadCleanupListener(STATUS_COMMITTED, cleanup));
    }

    /** Runs the cleanup if the current transaction rolls back; outside a transaction, there is nothing to undo. */
    static void afterRollback(Runnable cleanup) {
        if (TransactionSynchronizationManager.isSynchronizationActive()) {
            TransactionSynchronizationManager.registerSynchronization(
                    new UploadCleanupListener(STATUS_ROLLED_BACK, cleanup));
        }
    }

    @Override
    public void afterCompletion(int status) {
        if (status == outcome) {
            cleanup.run();
        }
    }

    /** Public paths distinguish assets of the same name in different upload directories. */
    static void deleteUnpublished(Path root, long ownerId, Set<String> retained) {
        if (!Files.isDirectory(root)) {
            return;
        }

        String ownFiles = OWNER_FILES.formatted(ownerId);

        try (Stream<Path> directories = Files.list(root)) {
            directories.filter(Files::isDirectory).forEach(directory -> deleteMatching(directory, ownFiles, retained));
        } catch (IOException exception) {
            log.warn("Could not list the uploads {}", root, exception);
        }
    }

    static void deleteQuietly(Path file) {
        try {
            Files.deleteIfExists(file);
        } catch (IOException exception) {
            log.warn("Could not delete the upload {}", file, exception);
        }
    }

    private static void deleteMatching(Path directory, String glob, Set<String> retained) {
        String prefix = FileStorageService.PUBLIC_PREFIX + directory.getFileName() + "/";

        try (DirectoryStream<Path> files = Files.newDirectoryStream(directory, glob)) {
            for (Path file : files) {
                if (!retained.contains(prefix + file.getFileName())) {
                    deleteQuietly(file);
                }
            }
        } catch (IOException exception) {
            log.warn("Could not list the uploads {}", directory, exception);
        }
    }
}
