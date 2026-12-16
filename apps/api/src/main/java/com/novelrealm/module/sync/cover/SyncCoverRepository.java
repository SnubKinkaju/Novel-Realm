package com.novelrealm.module.sync.cover;

import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/** The images of the members' custom covers, by member and hash. */
interface SyncCoverRepository extends Repository<MemberSyncStateEntity, Long> {

    @Query(value = "SELECT path FROM member_cover WHERE user_id = :user AND sha256 = :hash", nativeQuery = true)
    Optional<String> pathOf(@Param("user") long userId, @Param("hash") String sha256);

    @Query(value = "SELECT count(*) FROM member_cover WHERE user_id = :user", nativeQuery = true)
    long countOfMember(@Param("user") long userId);

    /** Stores the image, and answers 0 when the member stored it under this hash already. */
    @Modifying
    @Query(value = """
            INSERT INTO member_cover (user_id, sha256, path) VALUES (:user, :hash, :path)
            ON CONFLICT (user_id, sha256) DO NOTHING
            """, nativeQuery = true)
    int insertIfAbsent(@Param("user") long userId, @Param("hash") String sha256, @Param("path") String path);

    /** Deletes the images a day old that no novel of their member names any more, and answers their paths. */
    @Query(value = """
            DELETE FROM member_cover c
            WHERE c.created_at < now() - INTERVAL '1 day'
              AND NOT EXISTS (SELECT 1 FROM member_novel n WHERE n.user_id = c.user_id AND n.custom_cover = c.sha256)
            RETURNING c.path
            """, nativeQuery = true)
    List<String> purgeUnnamed();

    /** Whether the image was stored now: false when the member stored it under this hash already. */
    default boolean insert(long userId, String sha256, String path) {
        return insertIfAbsent(userId, sha256, path) == 1;
    }
}
