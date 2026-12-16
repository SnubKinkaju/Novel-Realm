package com.novelrealm.module.catalog.novel;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.transaction.IllegalTransactionStateException;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, NovelCatalogService.class, WorkMergeLogService.class})
class NovelCatalogServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private NovelCatalogService catalog;

    @Test
    void readsANovelOrFailsWithItsId() {
        long stored = catalog.create("Kept", "Author", null);

        assertThat(catalog.requireNovel(stored).title()).isEqualTo("Kept");
        assertThat(catalog.exists(stored)).isTrue();
        assertThat(catalog.exists(-1L)).isFalse();
        assertThatThrownBy(() -> catalog.requireNovel(-1L))
                .isInstanceOf(NovelNotFoundException.class)
                .extracting(exception -> ((NovelNotFoundException) exception).code().name())
                .isEqualTo("NOVEL_NOT_FOUND");
    }

    @Test
    void createsAWorkAndReadsThoseAmongTheIds() {
        long stored = catalog.create("Saga", "Author", "https://www.romans.example/saga.jpg");
        entities.flush();
        entities.clear();

        assertThat(catalog.novelsByIds(List.of(stored, -1L))).containsOnlyKeys(stored)
                .extractingByKey(stored)
                .satisfies(novel -> {
                    assertThat(novel.title()).isEqualTo("Saga");
                    assertThat(novel.author()).isEqualTo("Author");
                    assertThat(novel.coverImageUrl()).isEqualTo("https://www.romans.example/saga.jpg");
                    assertThat(novel.createdAt()).isNotNull();
                });
    }

    @Test
    void rewritesTheFieldsOfASheetAndTellsWhetherAnyChanged() {
        long stored = catalog.create("Saga", "Author", null);

        assertThat(catalog.rewriteFields(stored, "Saga", "Author", null)).isFalse();
        assertThat(catalog.rewriteFields(stored, "Saga", "Author", "https://www.romans.example/saga.jpg")).isTrue();
        assertThat(catalog.requireNovel(stored).coverImageUrl()).isEqualTo("https://www.romans.example/saga.jpg");
        assertThatThrownBy(() -> catalog.rewriteFields(-1L, "Saga", "Author", null))
                .isInstanceOf(NovelNotFoundException.class);
    }

    @Test
    void aSheetWithoutACoverKeepsTheCoverOfTheWork() {
        long stored = catalog.create("Saga", "Author", "https://www.romans.example/saga.jpg");

        assertThat(catalog.rewriteFields(stored, "Saga", "Author", null)).isFalse();
        assertThat(catalog.rewriteFields(stored, "Saga II", "Author", null)).isTrue();
        assertThat(catalog.requireNovel(stored).coverImageUrl()).isEqualTo("https://www.romans.example/saga.jpg");
        assertThat(catalog.requireNovel(stored).title()).isEqualTo("Saga II");
    }

    @Test
    @Transactional(propagation = Propagation.NOT_SUPPORTED)
    void createsAWorkOnlyWithinTheTransactionOfTheReport() {
        assertThatThrownBy(() -> catalog.create("Saga", "Author", null))
                .isInstanceOf(IllegalTransactionStateException.class);
    }

    @Test
    void anAbsorbedIdLeadsToTheWorkItWasMergedIntoAtTheEndOfTheChain() {
        long kept = catalog.create("Kept", "Author", null);
        merged(kept, kept + 1_000);
        merged(kept + 1_000, kept + 2_000);
        entities.clear();

        assertThat(catalog.requireCurrentNovel(kept + 2_000).id()).isEqualTo(kept);
        assertThat(catalog.requireCurrentNovel(kept + 1_000).id()).isEqualTo(kept);
        assertThat(catalog.currentWorkId(kept + 1_000)).contains(kept);
        assertThat(catalog.currentWorkId(kept + 3_000)).isEmpty();
        assertThatThrownBy(() -> catalog.requireCurrentNovel(kept + 3_000))
                .isInstanceOf(NovelNotFoundException.class);
    }

    private void merged(Long kept, Long absorbed) {
        entities.getEntityManager().createNativeQuery("""
                        INSERT INTO work_merge (kept_novel_id, absorbed_novel_id, absorbed_title)
                        VALUES (:kept, :absorbed, 'Absorbed')
                        """)
                .setParameter("kept", kept)
                .setParameter("absorbed", absorbed)
                .executeUpdate();
    }
}
