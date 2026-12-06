package com.novelrealm.module.ingestion.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;
import org.springframework.core.task.TaskRejectedException;

import com.novelrealm.module.ingestion.source.SourcePort;
import com.novelrealm.module.ingestion.sync.IngestionProgressService;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.QueuedImport;

@ExtendWith(MockitoExtension.class)
class AdminIngestionServiceTest {

    @Mock
    private IngestionJob job;

    @Mock
    private SourcePort source;

    private final IngestionProgressService progress = new IngestionProgressService();

    private AdminIngestionService service;

    @BeforeEach
    void createService() {
        service = new AdminIngestionService(job, progress, source);
        when(source.sourceKey()).thenReturn("chikari");
    }

    @Test
    void queuesTheImportBeforeLaunchingIt() {
        IngestionJobResponse response = service.queueImport("saga");

        assertThat(response).isEqualTo(new IngestionJobResponse(true, "chikari", "saga",
                "Import de « saga » ajouté à la file. Suis la progression ci-dessous."));
        assertThat(service.status().queue()).extracting(QueuedImport::slug).containsExactly("saga");
        verify(job).launchImport("saga");
    }

    @Test
    void refusesTheImportWhenTheQueueOfTheThreadIsFull() {
        doThrow(new TaskRejectedException("full")).when(job).launchImport("saga");

        IngestionJobResponse response = service.queueImport("saga");

        assertThat(response).isEqualTo(new IngestionJobResponse(false, "chikari", "saga",
                "Trop d'imports en attente. Réessaie quand la file se sera vidée."));
        assertThat(service.status().queue()).isEmpty();
    }

    @Test
    void startsAFullRun() {
        assertThat(service.startFullSync()).isEqualTo(new IngestionJobResponse(true, "chikari", "full-sync",
                "Cycle de synchronisation lancé en arrière-plan (ignoré si un autre est déjà en cours)."));
        verify(job).launchFullSync();
    }

    @Test
    void refusesTheFullRunWhenTheQueueOfTheThreadIsFull() {
        doThrow(new TaskRejectedException("full")).when(job).launchFullSync();

        assertThat(service.startFullSync()).isEqualTo(new IngestionJobResponse(false, "chikari", "full-sync",
                "Trop d'imports en attente. Réessaie quand la file se sera vidée."));
    }
}
