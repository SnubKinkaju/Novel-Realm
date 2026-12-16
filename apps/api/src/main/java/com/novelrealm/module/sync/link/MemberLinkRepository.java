package com.novelrealm.module.sync.link;

import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.Repository;
import org.springframework.data.repository.query.Param;

import com.novelrealm.module.sync.merge.MemberSyncStateEntity;

/**
 * Links the members' own rows to what a sheet report stored, each linked row taking the next seq of its member under
 * the lock of the member's syncs, the members locked in the order of their ids.
 */
interface MemberLinkRepository extends Repository<MemberSyncStateEntity, Long> {

    /** Links the members' novels at the address of an edition the report created. */
    @Modifying
    @Query(value = """
            WITH members AS (
                SELECT s.user_id, s.last_seq FROM member_sync_state s
                WHERE s.user_id IN (SELECT user_id FROM member_novel
                                    WHERE source = :source AND address = :address AND edition_id IS NULL)
                ORDER BY s.user_id FOR UPDATE
            ), linked AS (
                UPDATE member_novel n SET edition_id = :edition, seq = m.last_seq + 1
                FROM members m
                WHERE n.user_id = m.user_id AND n.source = :source AND n.address = :address AND n.edition_id IS NULL
                RETURNING n.user_id, n.seq
            )
            UPDATE member_sync_state s SET last_seq = linked.seq FROM linked WHERE s.user_id = linked.user_id
            """, nativeQuery = true)
    void linkNovels(@Param("edition") long editionId, @Param("source") String source,
            @Param("address") String address);

    /** Links the members' chapters at the addresses of the chapters the report added, one per index of the arrays. */
    @Modifying
    @Query(value = """
            WITH targets AS (
                SELECT mc.id, mc.user_id, added.id AS chapter_id
                FROM unnest(CAST(:addresses AS text[]), CAST(:ids AS bigint[])) AS added(address, id)
                JOIN member_chapter mc ON mc.address = added.address AND mc.chapter_id IS NULL
                JOIN member_novel n ON n.id = mc.member_novel_id AND n.edition_id = :edition
            ), members AS (
                SELECT s.user_id, s.last_seq FROM member_sync_state s
                WHERE s.user_id IN (SELECT user_id FROM targets) ORDER BY s.user_id FOR UPDATE
            ), numbered AS (
                SELECT t.id, t.chapter_id, m.last_seq + row_number() OVER (PARTITION BY t.user_id ORDER BY t.id) AS seq
                FROM targets t JOIN members m ON m.user_id = t.user_id
            ), linked AS (
                UPDATE member_chapter mc SET chapter_id = numbered.chapter_id, seq = numbered.seq
                FROM numbered WHERE mc.id = numbered.id
                RETURNING mc.user_id, mc.seq
            )
            UPDATE member_sync_state s SET last_seq = latest.seq
            FROM (SELECT user_id, max(seq) AS seq FROM linked GROUP BY user_id) latest
            WHERE s.user_id = latest.user_id
            """, nativeQuery = true)
    void linkChapters(@Param("addresses") String[] addresses, @Param("ids") Long[] chapterIds,
            @Param("edition") long editionId);
}
