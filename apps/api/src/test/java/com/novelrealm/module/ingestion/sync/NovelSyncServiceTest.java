package com.novelrealm.module.ingestion.sync;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.extension.ExtendWith;
import org.mockito.Mock;
import org.mockito.junit.jupiter.MockitoExtension;

import com.novelrealm.module.ingestion.sync.NovelDiscoveryService.DiscoverResult;
import com.novelrealm.module.ingestion.sync.NovelMaintenanceService.MaintenanceResult;
import com.novelrealm.module.ingestion.sync.NovelSyncService.RunSummary;

@ExtendWith(MockitoExtension.class)
class NovelSyncServiceTest {

    @Mock
    private NovelDiscoveryService discoverer;

    @Mock
    private NovelMaintenanceService maintainer;

    @Mock
    private NovelImportService importer;

    @Mock
    private IngestionLockService ingestionLock;

    private NovelSyncService service;

    @BeforeEach
    void createService() {
        service = new NovelSyncService(discoverer, maintainer, importer, ingestionLock);
    }

    @Test
    void discoversThenMaintains() {
        DiscoverResult discovery = new DiscoverResult(3, 2, 1);
        MaintenanceResult maintenance = new MaintenanceResult(5, 4, 1, 9, 0);
        when(discoverer.discoverNew()).thenReturn(discovery);
        when(maintainer.syncExisting()).thenReturn(maintenance);

        assertThat(service.runFullSync()).isEqualTo(new RunSummary(discovery, maintenance));
    }

    @Test
    void skipsTheRunWhileAnotherHoldsTheLock() {
        when(ingestionLock.runIfFree(any())).thenReturn(false);

        service.runExclusively();

        verifyNoInteractions(discoverer, maintainer);
    }

    @Test
    void keepsAnErrorOfTheRunFromItsCaller() {
        lockIsFree();
        when(discoverer.discoverNew()).thenThrow(new IllegalStateException("database down"));

        assertThatCode(service::runExclusively).doesNotThrowAnyException();
    }

    @Test
    void importsUnderTheIngestionLock() {
        lockIsFree();

        assertThat(service.importExclusively("saga")).isTrue();
        verify(importer).importNovel("saga");
    }

    @Test
    void skipsTheImportWhileAnotherRunHoldsTheLock() {
        when(ingestionLock.runIfFree(any())).thenReturn(false);

        assertThat(service.importExclusively("saga")).isFalse();
        verifyNoInteractions(importer);
    }

    @Test
    void keepsAnImportErrorFromItsCaller() {
        lockIsFree();
        when(importer.importNovel("saga")).thenThrow(new IllegalStateException("unexpected"));

        assertThat(service.importExclusively("saga")).isTrue();
    }

    private void lockIsFree() {
        when(ingestionLock.runIfFree(any())).thenAnswer(call -> {
            call.<Runnable>getArgument(0).run();

            return true;
        });
    }
}
