package com.novelrealm.module.ingestion.job;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;
import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.filter.OncePerRequestFilter;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.ActiveImport;
import com.novelrealm.module.ingestion.sync.IngestionStatusResponse.QueuedImport;

@WebMvcTest(controllers = AdminIngestionController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class AdminIngestionControllerTest {

    private static final int MULTIPLE_CHOICES = 300;
    private static final String ADMIN = "admin@example.com";
    private static final Instant STARTED_AT = Instant.parse("2026-11-02T08:00:00Z");

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private AdminAccessService adminAccess;

    @MockitoBean
    private AdminIngestionService ingestionService;

    @Test
    @WithMockUser(ADMIN)
    void acceptsAnImport() {
        when(ingestionService.queueImport("saga"))
                .thenReturn(new IngestionJobResponse(true, "chikari", "saga", "IMPORT_QUEUED", "Queued"));

        assertThat(mvc.post().uri("/api/admin/ingestion/novels/saga").with(csrf()))
                .hasStatus(HttpStatus.ACCEPTED)
                .bodyJson().isStrictlyEqualTo("""
                        {"accepted": true, "source": "chikari", "target": "saga", "code": "IMPORT_QUEUED", "message": "Queued"}
                        """);
    }

    @Test
    @WithMockUser(ADMIN)
    void answers503WhenTheQueueIsFull() {
        when(ingestionService.queueImport("saga"))
                .thenReturn(new IngestionJobResponse(false, "chikari", "saga", "IMPORT_QUEUE_FULL", "Full"));

        assertThat(mvc.post().uri("/api/admin/ingestion/novels/saga").with(csrf()))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson().extractingPath("$.accepted").isEqualTo(false);
    }

    @Test
    @WithMockUser(ADMIN)
    void showsTheImportRunningAndTheQueue() {
        when(ingestionService.status()).thenReturn(new IngestionStatusResponse(
                new ActiveImport("saga", "Saga", "downloading", 3, 10, 1, STARTED_AT),
                List.of(new QueuedImport("tale", STARTED_AT))));

        assertThat(mvc.get().uri("/api/admin/ingestion/status"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isLenientlyEqualTo("""
                        {"active": {"slug": "saga", "title": "Saga", "phase": "downloading",
                                    "done": 3, "total": 10, "skipped": 1},
                         "queue": [{"slug": "tale"}]}
                        """);
    }

    @Test
    @WithMockUser(ADMIN)
    void acceptsAFullRun() {
        when(ingestionService.startFullSync())
                .thenReturn(new IngestionJobResponse(true, "chikari", "full-sync", "FULL_SYNC_STARTED", "Started"));

        assertThat(mvc.post().uri("/api/admin/ingestion/sync").with(csrf()))
                .hasStatus(HttpStatus.ACCEPTED)
                .bodyJson().extractingPath("$.target").isEqualTo("full-sync");
    }

    @Test
    @WithMockUser(ADMIN)
    void answers503WhenTheQueueIsFullForAFullRun() {
        when(ingestionService.startFullSync())
                .thenReturn(new IngestionJobResponse(false, "chikari", "full-sync", "IMPORT_QUEUE_FULL", "Full"));

        assertThat(mvc.post().uri("/api/admin/ingestion/sync").with(csrf()))
                .hasStatus(HttpStatus.SERVICE_UNAVAILABLE)
                .bodyJson().extractingPath("$.accepted").isEqualTo(false);
    }

    @Test
    @WithMockUser("reader@example.com")
    void forbidsAUserWhoIsNotAnAdministrator() {
        doThrow(new ApiException(Platform.ACCESS_FORBIDDEN)).when(adminAccess).require(any());

        var result = mvc.post().uri("/api/admin/ingestion/sync").with(csrf()).exchange();

        assertThat(result).hasStatus(HttpStatus.FORBIDDEN);
        assertThat(result).bodyJson().extractingPath("$.code").isEqualTo("ACCESS_FORBIDDEN");
        assertThat(result).bodyJson().extractingPath("$.args").isEqualTo(java.util.Map.of());
        verifyNoInteractions(ingestionService);
    }

    /** The security configuration of the account module answers 401; this slice only proves the call is refused. */
    @Test
    void refusesAnAnonymousCaller() {
        int status = mvc.get().uri("/api/admin/ingestion/status").exchange().getResponse().getStatus();

        assertThat(status).isGreaterThanOrEqualTo(MULTIPLE_CHOICES);
        verifyNoInteractions(ingestionService);
    }
}
