package com.novelrealm.module.notification.device;

import java.time.Instant;
import java.util.List;
import java.util.Optional;
import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Modifying;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

interface PushDeviceRepository extends JpaRepository<PushDeviceEntity, Long> {

    Optional<PushDeviceEntity> findByToken(String token);

    List<PushDeviceEntity> findByUserId(Long userId);

    @Modifying
    @Query("delete from PushDeviceEntity x where x.token = :token")
    int deleteByToken(@Param("token") String token);

    @Modifying
    @Query("delete from PushDeviceEntity x where x.token = :token and x.userId = :userId")
    int deleteByTokenAndUserId(@Param("token") String token, @Param("userId") Long userId);

    @Modifying
    @Query("delete from PushDeviceEntity x where x.lastSeenAt < :before")
    int deleteUnseenSince(@Param("before") Instant before);
}
