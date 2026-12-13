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
import org.springframework.context.support.ResourceBundleMessageSource;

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
        var messages = new ResourceBundleMessageSource();
        messages.setBasename("i18n/ingestion/messages");
        messages.setDefaultEncoding("UTF-8");

        service = new AdminIngestionService(job, progress, source, messages);
        when(source.sourceKey()).thenReturn("chikari");
    }

    @Test
    void queuesTheImportBeforeLaunchingIt() {
        IngestionJobResponse response = service.queueImport("saga");

        assertThat(response.code()).isEqualTo("IMPORT_QUEUED");
        assertThat(response.message()).contains("saga");
        assertThat(service.status().queue()).extracting(QueuedImport::slug).containsExactly("saga");
        verify(job).launchImport("saga");
    }

    @Test
    void refusesTheImportWhenTheQueueOfTheThreadIsFull() {
        doThrow(new TaskRejectedException("full")).when(job).launchImport("saga");

        IngestionJobResponse response = service.queueImport("saga");

        assertThat(response.code()).isEqualTo("IMPORT_QUEUE_FULL");
        assertThat(service.status().queue()).isEmpty();
    }

    @Test
    void startsAFullRun() {
        assertThat(service.startFullSync().code()).isEqualTo("FULL_SYNC_STARTED");
        verify(job).launchFullSync();
    }

    @Test
    void refusesTheFullRunWhenTheQueueOfTheThreadIsFull() {
        doThrow(new TaskRejectedException("full")).when(job).launchFullSync();

        assertThat(service.startFullSync().code()).isEqualTo("IMPORT_QUEUE_FULL");
    }
}
