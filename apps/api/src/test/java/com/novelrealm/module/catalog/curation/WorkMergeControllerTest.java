package com.novelrealm.module.catalog.curation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

import java.time.Instant;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.webmvc.test.autoconfigure.WebMvcTest;
import org.springframework.context.annotation.ComponentScan;
import org.springframework.context.annotation.FilterType;
import org.springframework.http.HttpStatus;
import org.springframework.http.MediaType;
import org.springframework.security.test.context.support.WithMockUser;
import org.springframework.test.context.bean.override.mockito.MockitoBean;
import org.springframework.test.web.servlet.assertj.MockMvcTester;
import org.springframework.web.filter.OncePerRequestFilter;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.catalog.failure.CatalogErrorKind;
import com.novelrealm.module.catalog.merge.WorkMergeResponse;
import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;

@WebMvcTest(controllers = WorkMergeController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class WorkMergeControllerTest {

    private static final String ADMIN = "admin@example.com";
    private static final String MERGE = "/api/admin/works/merge";
    private static final WorkMergeRequest SAGA_INTO_TALE = new WorkMergeRequest(4L, 9L);

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private AdminAccessService adminAccess;

    @MockitoBean
    private WorkMergeService mergeService;

    @Test
    @WithMockUser(ADMIN)
    void answersTheMergeItsLogKeeps() {
        when(mergeService.merge(ADMIN, SAGA_INTO_TALE)).thenReturn(
                new WorkMergeResponse(4L, 9L, "Saga", 2L, Instant.parse("2026-12-14T10:00:00Z")));

        assertThat(mvc.post().uri(MERGE).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keptNovelId\":4,\"absorbedNovelId\":9}"))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"keptNovelId": 4, "absorbedNovelId": 9, "absorbedTitle": "Saga", "mergedBy": 2,
                         "mergedAt": "2026-12-14T10:00:00Z"}
                        """);
    }

    @Test
    @WithMockUser(ADMIN)
    void refusesAMissingOrNegativeId() {
        assertThat(mvc.post().uri(MERGE).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keptNovelId\":-4}"))
                .hasStatus(HttpStatus.BAD_REQUEST)
                .bodyJson().isLenientlyEqualTo("""
                        {"code": "VALIDATION_FAILED",
                         "violations": [{"field": "absorbedNovelId", "code": "FIELD_REQUIRED"},
                                        {"field": "keptNovelId", "code": "INVALID_ID"}]}
                        """);
        verifyNoInteractions(mergeService);
    }

    @Test
    @WithMockUser(ADMIN)
    void answersARefusedMergeWithItsCode() {
        when(mergeService.merge(ADMIN, SAGA_INTO_TALE))
                .thenThrow(new WorkMergeRefusedException(CatalogErrorKind.WORK_MERGE_TWO_SOURCES));

        assertThat(mvc.post().uri(MERGE).with(csrf())
                        .header("Accept-Language", "en")
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keptNovelId\":4,\"absorbedNovelId\":9}"))
                .hasStatus(HttpStatus.CONFLICT)
                .bodyJson().isLenientlyEqualTo("""
                        {"code": "WORK_MERGE_TWO_SOURCES",
                         "message": "Both works are imported from a source, and the import can follow only one of them."}
                        """);
    }

    @Test
    @WithMockUser("reader@example.com")
    void forbidsAUserWhoIsNotAnAdministrator() {
        doThrow(new ApiException(Platform.ACCESS_FORBIDDEN)).when(adminAccess).require(any());

        assertThat(mvc.post().uri(MERGE).with(csrf())
                        .contentType(MediaType.APPLICATION_JSON)
                        .content("{\"keptNovelId\":4,\"absorbedNovelId\":9}"))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson().extractingPath("$.code").isEqualTo("ACCESS_FORBIDDEN");
        verifyNoInteractions(mergeService);
    }
}
