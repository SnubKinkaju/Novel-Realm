package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.ActiveImport;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.QueuedImport;

class IngestionProgressServiceTest {

    private final IngestionProgressService progress = new IngestionProgressService();

    @Test
    void followsAnImportFromTheQueueToItsEnd() {
        progress.enqueue("saga");
        progress.enqueue("tale");

        progress.start("saga");
        assertThat(progress.snapshot().queue()).extracting(QueuedImport::slug).containsExactly("tale");
        assertThat(progress.snapshot().active().phase()).isEqualTo("fetching-detail");
        assertThat(progress.snapshot().active().title()).isEqualTo("saga");

        progress.enter(ImportStatus.DOWNLOADING, "Saga", 10);
        progress.progress(3, 0);
        progress.progress(1, 2);
        ActiveImport active = progress.snapshot().active();
        assertThat(active.title()).isEqualTo("Saga");
        assertThat(active.phase()).isEqualTo("downloading");
        assertThat(active.done()).isEqualTo(4);
        assertThat(active.skipped()).isEqualTo(2);
        assertThat(active.total()).isEqualTo(10);

        progress.finish("saga");
        assertThat(progress.snapshot().active()).isNull();
    }

    @Test
    void ignoresTheEndOfAnotherImport() {
        progress.start("saga");

        progress.finish("tale");

        assertThat(progress.snapshot().active().slug()).isEqualTo("saga");
    }
}
