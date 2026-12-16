package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NovelCatalogService.class, EditionService.class,
        WorkMergeLogService.class})
class NovelCatalogServiceMergeTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelCatalogService merges;

    @Test
    void locksTwoWorksThatExistAndAnswersTheTitleOfTheAbsorbedOne() {
        long kept = merges.create("Kept", "Author", null);
        long absorbed = merges.create("Absorbed", "Author", null);
        entities.flush();

        assertThat(merges.lockForMerge(kept, absorbed)).contains("Absorbed");
        assertThat(merges.lockForMerge(absorbed, kept)).contains("Kept");
        assertThat(merges.lockForMerge(kept, -1L)).isEmpty();
        assertThat(merges.lockForMerge(-1L, absorbed)).isEmpty();
    }

    @Test
    void theRowOfTheAbsorbedWorkGoesAndTheKeptWorkStays() {
        long kept = merges.create("Kept", "Author", null);
        long absorbed = merges.create("Absorbed", "Author", null);
        entities.flush();
        entities.clear();

        merges.absorb(absorbed);
        entities.flush();
        entities.clear();

        assertThat(merges.exists(absorbed)).isFalse();
        assertThat(merges.exists(kept)).isTrue();
        assertThatThrownBy(() -> merges.absorb(absorbed)).isInstanceOf(NovelNotFoundException.class);
    }
}
