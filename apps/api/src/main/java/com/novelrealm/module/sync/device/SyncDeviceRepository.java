package com.novelrealm.module.sync.device;

import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/** The sync state of the members, the batches they sent and the devices that sent them. */
interface SyncDeviceRepository extends Repository<MemberSyncStateEntity, Long> {

    /** Chapter progress, category memberships and shared shelves follow their parent rows. */
    @Modifying
    @Query(value = """
            WITH novels AS (DELETE FROM member_novel WHERE user_id = :user),
                 categories AS (DELETE FROM member_category WHERE user_id = :user),
                 preferences AS (DELETE FROM member_preference WHERE user_id = :user),
                 history AS (DELETE FROM member_history_clear WHERE user_id = :user),
                 covers AS (DELETE FROM member_cover WHERE user_id = :user),
                 devices AS (DELETE FROM sync_device WHERE user_id = :user),
                 batches AS (DELETE FROM sync_batch WHERE user_id = :user)
            DELETE FROM member_sync_state WHERE user_id = :user
            """, nativeQuery = true)
    void eraseLibraryAndSync(@Param("user") long userId);

    @Modifying
    @Query(value = "INSERT INTO member_sync_state (user_id) VALUES (:user) ON CONFLICT (user_id) DO NOTHING",
            nativeQuery = true)
    void createState(@Param("user") long userId);

    @Query(value = "SELECT last_seq FROM member_sync_state WHERE user_id = :user FOR UPDATE", nativeQuery = true)
    long findLastSeqForUpdate(@Param("user") long userId);

    @Modifying
    @Query(value = "UPDATE member_sync_state SET last_seq = :lastSeq WHERE user_id = :user", nativeQuery = true)
    void saveLastSeq(@Param("user") long userId, @Param("lastSeq") long lastSeq);

    @Query(value = "SELECT EXISTS (SELECT 1 FROM sync_batch WHERE user_id = :user AND batch_id = :batch)",
            nativeQuery = true)
    boolean batchKnown(@Param("user") long userId, @Param("batch") UUID batchId);

    @Query(value = "SELECT last_batch_id FROM sync_device WHERE user_id = :user AND device_id = :device",
            nativeQuery = true)
    Optional<UUID> findLastBatchOf(@Param("user") long userId, @Param("device") UUID deviceId);

    @Modifying
    @Query(value = """
            INSERT INTO sync_batch (user_id, batch_id, device_id) VALUES (:user, :batch, :device)
            ON CONFLICT (user_id, batch_id) DO NOTHING
            """, nativeQuery = true)
    void insertBatch(@Param("user") long userId, @Param("batch") UUID batchId, @Param("device") UUID deviceId);

    @Modifying
    @Query(value = """
            INSERT INTO sync_device (user_id, device_id, last_batch_id, last_seen_at)
            VALUES (:user, :device, :batch, now())
            ON CONFLICT (user_id, device_id) DO UPDATE SET last_batch_id = EXCLUDED.last_batch_id,
                                                           last_seen_at = EXCLUDED.last_seen_at
            """, nativeQuery = true)
    void saveDevice(@Param("user") long userId, @Param("device") UUID deviceId, @Param("batch") UUID batchId);

    @Modifying
    @Query(value = "DELETE FROM sync_batch WHERE applied_at < :before", nativeQuery = true)
    int purgeBatchesBefore(@Param("before") Instant before);

    /** Takes the lock of the member's syncs until the transaction ends, and answers the last seq of their rows. */
    default long lockState(long userId) {
        createState(userId);

        return findLastSeqForUpdate(userId);
    }

    default void recordBatch(long userId, UUID deviceId, UUID batchId) {
        insertBatch(userId, batchId, deviceId);
        saveDevice(userId, deviceId, batchId);
    }
}
