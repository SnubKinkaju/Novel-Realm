package com.novelrealm.module.catalog.genre;

import java.util.Collection;
import java.util.List;
import java.util.Optional;

import org.springframework.data.jpa.repository.JpaRepository;
import org.springframework.data.jpa.repository.Query;
import org.springframework.data.repository.query.Param;

public interface GenreRepository extends JpaRepository<GenreEntity, Long> {

    Optional<GenreEntity> findByName(String name);

    /** The genres of these names whatever their case: {@code lowerCaseNames} are in lower case. */
    @Query("select g from GenreEntity g where lower(g.name) in :names")
    List<GenreEntity> findAllByLowerCaseNames(@Param("names") Collection<String> lowerCaseNames);
}
