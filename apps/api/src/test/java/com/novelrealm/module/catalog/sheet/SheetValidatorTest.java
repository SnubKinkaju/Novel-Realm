package com.novelrealm.module.catalog.sheet;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Set;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.catalog.extension.ExtensionIndexService;
import com.novelrealm.module.catalog.extension.ExtensionSiteResponse;
import com.novelrealm.module.catalog.extension.UnknownSourceException;
import com.novelrealm.module.catalog.sheet.SheetReportRequest.SheetChapterRequest;
import com.novelrealm.platform.web.ApiException;

class SheetValidatorTest {

    private static final ExtensionSiteResponse ROMANS =
            new ExtensionSiteResponse("romans", "romans", "fr", Set.of("www.romans.example", "romans-miroir.example"));

    private final ExtensionIndexService extensionIndex = mock(ExtensionIndexService.class);
    private final SheetValidator validator = new SheetValidator(extensionIndex);

    @Test
    void keepsTheAddressesOnTheHostsOfTheSourceRelativeToItsSite() {
        when(extensionIndex.requireSite("romans")).thenReturn(ROMANS);

        SheetReportRequest validated = validator.validated(report("romans", "fr",
                "https://www.romans.example/roman/saga/", "https://romans-miroir.example/roman/saga/1?page=2#top"));

        assertThat(validated.address()).isEqualTo("/roman/saga/");
        assertThat(validated.chapters()).extracting(SheetChapterRequest::address)
                .containsExactly("/roman/saga/1?page=2#top");
    }

    @Test
    void keepsAReportOfALanguageVariantUnderTheFamilyOfItsSite() {
        when(extensionIndex.requireSite("romans-be"))
                .thenReturn(new ExtensionSiteResponse("romans-be", "romans", "fr", ROMANS.hosts()));

        SheetReportRequest validated = validator.validated(report("romans-be", "fr", "/roman/saga", "/roman/saga/1"));

        assertThat(validated.source()).isEqualTo("romans");
        assertThat(validator.familyOf("romans-be")).isEqualTo("romans");
    }

    @Test
    void looksUpASourceTheIndexDoesNotListUnderItsOwnKey() {
        when(extensionIndex.requireSite("legacy")).thenThrow(new UnknownSourceException());

        assertThat(validator.familyOf("legacy")).isEqualTo("legacy");
    }

    @Test
    void keepsACoverOnAHostOfTheSourceAndDropsOneElsewhere() {
        when(extensionIndex.requireSite("romans")).thenReturn(ROMANS);

        SheetReportRequest onSite = validator.validated(covered("https://romans-miroir.example/covers/saga.jpg"));
        SheetReportRequest elsewhere = validator.validated(covered("https://img.example/saga.jpg"));

        assertThat(onSite.coverUrl()).isEqualTo("https://romans-miroir.example/covers/saga.jpg");
        assertThat(elsewhere.coverUrl()).isNull();
    }

    @Test
    void keepsACoverOnASubdomainOrAHostOfTheCoversOfTheSourceAsTheSyncDoes() {
        when(extensionIndex.requireSite("romans")).thenReturn(new ExtensionSiteResponse("romans", "romans", "fr",
                ROMANS.hosts(), Set.of("www.romanscdn.example")));

        SheetReportRequest subdomain = validator.validated(covered("https://images.romans.example/saga.jpg"));
        SheetReportRequest cdn = validator.validated(covered("https://www.romanscdn.example/covers/saga.webp"));
        SheetReportRequest lookalike = validator.validated(covered("https://evilromans.example/saga.jpg"));

        assertThat(subdomain.coverUrl()).isEqualTo("https://images.romans.example/saga.jpg");
        assertThat(cdn.coverUrl()).isEqualTo("https://www.romanscdn.example/covers/saga.webp");
        assertThat(lookalike.coverUrl()).isNull();
    }

    @Test
    void keepsAnAddressFromTheRootOfTheSiteAsItIs() {
        assertThat(SheetValidator.relativeAddress(ROMANS, " /roman/saga ")).isEqualTo("/roman/saga");
        assertThat(SheetValidator.relativeAddress(ROMANS, "/roman/saga?page=2#top"))
                .isEqualTo("/roman/saga?page=2#top");
        assertThat(SheetValidator.relativeAddress(ROMANS, "//WWW.Romans.example")).isEqualTo("/");
    }

    @Test
    void refusesARelativeAddressThatTheAppWouldReadOnAnotherHost() {
        for (String address : List.of("roman/saga", "@evil.example/roman/saga", ":1@evil.example/roman/saga",
                ".evil.example/roman/saga", "/\\evil.example/roman/saga", "?page=2", "/roman/saga\tevil",
                "/roman\n/saga", "https://www.romans.example//evil.example/roman/saga")) {
            assertThatThrownBy(() -> SheetValidator.relativeAddress(ROMANS, address))
                    .as(address)
                    .isInstanceOfSatisfying(ApiException.class,
                            refused -> assertThat(refused.code().name()).isEqualTo("ADDRESS_NOT_ON_SOURCE"));
        }
    }

    @Test
    void refusesAReportWhosePageOrChapterHasNoPathFromTheRoot() {
        when(extensionIndex.requireSite("romans")).thenReturn(ROMANS);
        SheetReportRequest page = report("romans", "fr", "@evil.example/roman/saga", "/roman/saga/1");
        SheetReportRequest chapter = report("romans", "fr", "/roman/saga", "@evil.example/roman/saga/1");

        assertThatThrownBy(() -> validator.validated(page)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("ADDRESS_NOT_ON_SOURCE"));
        assertThatThrownBy(() -> validator.validated(chapter)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("ADDRESS_NOT_ON_SOURCE"));
    }

    @Test
    void refusesAnAddressOnAnotherSiteOrOfAnotherScheme() {
        for (String address : List.of("https://elsewhere.example/roman/saga", "//elsewhere.example/saga",
                "ftp://www.romans.example/saga", "javascript:alert(1)", "https://www.romans.example:bad/saga")) {
            assertThatThrownBy(() -> SheetValidator.relativeAddress(ROMANS, address))
                    .as(address)
                    .isInstanceOfSatisfying(ApiException.class,
                            refused -> assertThat(refused.code().name()).isEqualTo("ADDRESS_NOT_ON_SOURCE"));
        }
    }

    @Test
    void refusesAChapterOnAnotherSite() {
        when(extensionIndex.requireSite("romans")).thenReturn(ROMANS);
        SheetReportRequest report = report("romans", "fr", "/roman/saga", "https://elsewhere.example/1");

        assertThatThrownBy(() -> validator.validated(report)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("ADDRESS_NOT_ON_SOURCE"));
    }

    @Test
    void refusesALanguageTheSourceDoesNotPublishIn() {
        when(extensionIndex.requireSite("romans")).thenReturn(ROMANS);
        SheetReportRequest report = report("romans", "en", "/roman/saga", "/roman/saga/1");

        assertThatThrownBy(() -> validator.validated(report)).isInstanceOfSatisfying(ApiException.class,
                refused -> assertThat(refused.code().name()).isEqualTo("SOURCE_LANGUAGE_MISMATCH"));
    }

    @Test
    void acceptsEveryLanguageOfASiteOfSeveral() {
        when(extensionIndex.requireSite("polyglot"))
                .thenReturn(new ExtensionSiteResponse("polyglot", "polyglot", "all", Set.of("polyglot.example")));

        SheetReportRequest validated = validator.validated(report("polyglot", "pt-BR", "/saga", "/saga/1"));

        assertThat(validated.language()).isEqualTo("pt-BR");
    }

    @Test
    void refusesASourceTheIndexDoesNotList() {
        when(extensionIndex.requireSite("legacy")).thenThrow(new UnknownSourceException());
        SheetReportRequest report = report("legacy", "en", "saga", "saga/1");

        assertThatThrownBy(() -> validator.validated(report)).isInstanceOf(UnknownSourceException.class);
    }

    private static SheetReportRequest covered(String cover) {
        return new SheetReportRequest("romans", "/roman/saga", "fr", "Saga", null, cover, null, List.of());
    }

    private static SheetReportRequest report(String source, String language, String address, String chapter) {
        return new SheetReportRequest(source, address, language, "Saga", null, null, null,
                List.of(new SheetChapterRequest(chapter, "One", null, null)));
    }
}
