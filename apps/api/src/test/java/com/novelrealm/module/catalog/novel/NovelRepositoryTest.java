package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;

@DataJpaTest
@Import(PostgresContainerConfiguration.class)
class NovelRepositoryTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelRepository novels;

    @Test
    void locksTheWorksThatExistAmongTheIdsTheLowestIdFirst() {
        NovelEntity first = entities.persist(novel("first"));
        NovelEntity second = entities.persist(novel("second"));
        entities.flush();

        assertThat(novels.lockAllById(List.of(second.getId(), -1L, first.getId())))
                .extracting(NovelEntity::getId).containsExactly(first.getId(), second.getId());
    }

    private static NovelEntity novel(String title) {
        return new NovelEntity("Title " + title, "Author", null);
    }
}
