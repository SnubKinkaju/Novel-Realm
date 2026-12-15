package com.novelrealm.module.catalog.curation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.doThrow;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;
import static org.springframework.security.test.web.servlet.request.SecurityMockMvcRequestPostProcessors.csrf;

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
import com.novelrealm.module.catalog.edition.EditionNotFoundException;
import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;

@WebMvcTest(controllers = UnconfirmedChapterController.class,
        excludeFilters = @ComponentScan.Filter(type = FilterType.ASSIGNABLE_TYPE, classes = OncePerRequestFilter.class))
class UnconfirmedChapterControllerTest {

    private static final String UNCONFIRMED = "/api/admin/editions/12/unconfirmed-chapters";

    @Autowired
    private MockMvcTester mvc;

    @MockitoBean
    private AdminAccessService adminAccess;

    @MockitoBean
    private UnconfirmedChapterService unconfirmedChapters;

    @Test
    @WithMockUser("admin@example.com")
    void answersHowManyChaptersWent() {
        when(unconfirmedChapters.remove(12L)).thenReturn(new UnconfirmedChapterPurgeResponse(12L, 3));

        assertThat(mvc.delete().uri(UNCONFIRMED).with(csrf()))
                .hasStatus(HttpStatus.OK)
                .bodyJson().isStrictlyEqualTo("""
                        {"editionId": 12, "removed": 3}
                        """);
    }

    @Test
    @WithMockUser("admin@example.com")
    void answersAnUnknownEditionWithItsCode() {
        when(unconfirmedChapters.remove(12L)).thenThrow(new EditionNotFoundException());

        assertThat(mvc.delete().uri(UNCONFIRMED).with(csrf()))
                .hasStatus(HttpStatus.NOT_FOUND)
                .bodyJson().extractingPath("$.code").isEqualTo("EDITION_NOT_FOUND");
    }

    @Test
    @WithMockUser("reader@example.com")
    void forbidsAUserWhoIsNotAnAdministrator() {
        doThrow(new ApiException(Platform.ACCESS_FORBIDDEN)).when(adminAccess).require(any());

        assertThat(mvc.delete().uri(UNCONFIRMED).with(csrf()))
                .hasStatus(HttpStatus.FORBIDDEN)
                .bodyJson().extractingPath("$.code").isEqualTo("ACCESS_FORBIDDEN");
        verifyNoInteractions(unconfirmedChapters);
    }
}
