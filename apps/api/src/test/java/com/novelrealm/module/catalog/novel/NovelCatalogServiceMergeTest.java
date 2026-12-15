package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;

import java.util.Objects;
import java.util.Set;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.genre.GenreEntity;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.NovelCatalogService.MergedWorks;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NovelCatalogService.class, EditionService.class,
        WorkMergeLogService.class})
class NovelCatalogServiceMergeTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelCatalogService merges;

    @Test
    void locksTwoWorksThatExistAndTellsWhetherTheIngestionImportsBoth() {
        NovelEntity kept = entities.persist(novel("kept"));
        NovelEntity absorbed = entities.persist(novel("absorbed"));
        NovelEntity imported = entities.persist(novel("imported"));
        NovelEntity alsoImported = entities.persist(novel("also-imported"));
        imported.attachSource("chikari", 1L, "imported");
        alsoImported.attachSource("chikari", 2L, "also-imported");
        entities.flush();

        assertThat(merges.lockForMerge(kept.getId(), absorbed.getId())).contains(new MergedWorks("absorbed", false));
        assertThat(merges.lockForMerge(imported.getId(), absorbed.getId())).contains(new MergedWorks("absorbed", false));
        assertThat(merges.lockForMerge(imported.getId(), alsoImported.getId()))
                .contains(new MergedWorks("also-imported", true));
        assertThat(merges.lockForMerge(kept.getId(), -1L)).isEmpty();
        assertThat(merges.exists(kept.getId())).isTrue();
        assertThat(merges.exists(-1L)).isFalse();
    }

    @Test
    void theKeptWorkTakesTheGenresAndTheSourceOfTheAbsorbedWorkWhoseRowGoes() {
        GenreEntity romance = entities.persist(new GenreEntity("Romance"));
        GenreEntity action = entities.persist(new GenreEntity("Action"));
        NovelEntity kept = novel("kept");
        kept.setGenres(Set.of(romance));
        NovelEntity absorbed = novel("absorbed");
        absorbed.setGenres(Set.of(romance, action));
        absorbed.attachSource("chikari", 7L, "absorbed-at-source");
        Long keptId = entities.persist(kept).getId();
        Long absorbedId = entities.persist(absorbed).getId();
        entities.flush();
        entities.clear();

        merges.absorb(keptId, absorbedId);
        entities.flush();
        entities.clear();

        NovelEntity merged = Objects.requireNonNull(entities.find(NovelEntity.class, keptId));
        assertThat(merged.getGenres()).extracting(GenreEntity::getName).containsExactlyInAnyOrder("Romance", "Action");
        assertThat(merged.getSource()).isEqualTo("chikari");
        assertThat(merged.getSourceId()).isEqualTo(7L);
        assertThat(entities.find(NovelEntity.class, absorbedId)).isNull();
    }

    @Test
    void aKeptWorkOfTheIngestionKeepsItsOwnSource() {
        NovelEntity kept = novel("kept");
        kept.attachSource("chikari", 3L, "kept-at-source");
        Long keptId = entities.persist(kept).getId();
        Long absorbedId = entities.persist(novel("absorbed")).getId();
        entities.flush();
        entities.clear();

        merges.absorb(keptId, absorbedId);
        entities.flush();
        entities.clear();

        assertThat(Objects.requireNonNull(entities.find(NovelEntity.class, keptId)).getSourceId()).isEqualTo(3L);
    }

    private static NovelEntity novel(String slug) {
        return new NovelEntity(slug, slug, "Author", NovelStatus.ONGOING);
    }
}
