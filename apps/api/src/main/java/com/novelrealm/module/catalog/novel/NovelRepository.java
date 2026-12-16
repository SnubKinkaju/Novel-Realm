package com.novelrealm.module.catalog.novel;

import java.util.Collection;
import java.util.List;

import jakarta.persistence.LockModeType;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Lock;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface NovelRepository extends JpaRepository<NovelEntity, Long> {

    /** The novels of these ids, locked until the transaction ends, the lowest id first. */
    @Lock(LockModeType.PESSIMISTIC_WRITE)
    @Query("select n from NovelEntity n where n.id in :ids order by n.id")
    List<NovelEntity> lockAllById(@Param("ids") Collection<Long> ids);
}
