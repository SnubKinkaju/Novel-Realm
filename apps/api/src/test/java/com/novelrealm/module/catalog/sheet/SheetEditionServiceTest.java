package com.novelrealm.module.catalog.sheet;

import static com.novelrealm.module.catalog.sheet.SheetServiceTest.SOURCE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.beans.factory.annotation.Autowired;
import org.springframework.boot.data.jpa.test.autoconfigure.DataJpaTest;
import org.springframework.boot.jpa.test.autoconfigure.TestEntityManager;
import org.springframework.context.annotation.Import;
import org.springframework.test.context.bean.override.mockito.MockitoBean;

import com.novelrealm.PostgresContainerConfiguration;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterIndexService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.merge.WorkMergeLogService;
import com.novelrealm.module.catalog.novel.CatalogImportService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.sheet.SheetLookupRequest.SheetAddressRequest;

@DataJpaTest
@Import({PostgresContainerConfiguration.class, SheetEditionService.class, EditionService.class,
        CatalogImportService.class, ChapterCatalogService.class, ChapterIndexService.class, WorkMergeLogService.class,
        NovelCatalogService.class})
class SheetEditionServiceTest {

    @Autowired
    private TestEntityManager entities;

    @Autowired
    private SheetEditionService sheetEditions;

    @MockitoBean
    private AttemptThrottleService throttle;

    @Test
    void createsOneWorkPerPageAndFindsTheSamePageAgain() {
        long reporter = SheetServiceTest.member(entities, "reader");

        SheetEditionService.ReportedEdition first = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        SheetEditionService.ReportedEdition again = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        SheetEditionService.ReportedEdition other = sheetEditions.editionOf(sheet("/roman/autre", "Saga"), reporter);

        assertThat(first.created()).isTrue();
        assertThat(again.created()).isFalse();
        assertThat(again.edition()).isEqualTo(first.edition());
        assertThat(other.edition().novelId()).isNotEqualTo(first.edition().novelId());
        assertThat(slugOf(other.edition())).isEqualTo("saga-romans-2");
        verify(throttle, times(2)).requireSheetCreationAllowed(reporter);
    }

    @Test
    void tellsWhetherTheMemberWhoReportsCreatedTheEdition() {
        long reporter = SheetServiceTest.member(entities, "reader");
        long other = SheetServiceTest.member(entities, "other");

        SheetEditionService.ReportedEdition first = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        SheetEditionService.ReportedEdition again = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        SheetEditionService.ReportedEdition byOther = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), other);

        assertThat(first.byCreator()).isTrue();
        assertThat(again.byCreator()).isTrue();
        assertThat(byOther.byCreator()).isFalse();
    }

    @Test
    void aReportOfAWorkTheIngestionImportsLeavesItsFieldsAndItsChaptersToTheIngestion() {
        long reporter = SheetServiceTest.member(entities, "reader");
        SheetEditionService.ReportedEdition first = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        adopted(first.edition());
        dueForRewrite(first.edition());

        SheetEditionService.ReportedEdition again =
                sheetEditions.editionOf(sheet("/roman/saga", "Saga, renamed"), reporter);

        assertThat(first.ingested()).isFalse();
        assertThat(again.ingested()).isTrue();
        assertThat(titleOf(first.edition())).isEqualTo("Saga");
    }

    @Test
    void aPageTheIngestionHasNotImportedIsTheReportsWhateverElseItImportsFromTheSource() {
        long reporter = SheetServiceTest.member(entities, "reader");
        SheetEditionService.ReportedEdition first = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        imported(SOURCE);
        dueForRewrite(first.edition());

        SheetEditionService.ReportedEdition again =
                sheetEditions.editionOf(sheet("/roman/saga", "Saga, renamed"), reporter);

        assertThat(again.ingested()).isFalse();
        assertThat(titleOf(first.edition())).isEqualTo("Saga, renamed");
    }

    @Test
    void theChaptersReportsStoredStayTheirsOnceTheIngestionAdoptsTheWork() {
        long reporter = SheetServiceTest.member(entities, "reader");
        SheetEditionService.ReportedEdition first = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), reporter);
        reportedChapter(first.edition());
        adopted(first.edition());
        dueForRewrite(first.edition());

        SheetEditionService.ReportedEdition again =
                sheetEditions.editionOf(sheet("/roman/saga", "Saga, renamed"), reporter);

        assertThat(again.ingested()).isFalse();
        assertThat(titleOf(first.edition())).isEqualTo("Saga");
    }

    @Test
    void namesTheWorkOfASheetAfterItsTitleInAsciiAndItsSource() {
        assertThat(SheetEditionService.slugOf("L'Épée du Néant !", "romans")).isEqualTo("l-epee-du-neant-romans");
        assertThat(SheetEditionService.slugOf("剣の王", "romans")).isEqualTo("novel-romans");
        assertThat(SheetEditionService.slugOf("a".repeat(300), "romans")).hasSize(200 + "-romans".length());
    }

    @Test
    void tellsWhichPagesAreKnownWithTheRatingAndTheReadersOfTheirWork() {
        long alice = SheetServiceTest.member(entities, "alice");
        long bruno = SheetServiceTest.member(entities, "bruno");
        EditionResponse saga = sheetEditions.editionOf(sheet("/roman/saga", "Saga"), alice).edition();
        EditionResponse tale = sheetEditions.editionOf(sheet("/roman/conte", "Conte"), alice).edition();
        rate(alice, saga.novelId(), 4);
        rate(bruno, saga.novelId(), 5);
        follow(alice, saga);

        List<SheetLookupResponse> known = sheetEditions.lookup(new SheetLookupRequest(List.of(
                new SheetAddressRequest(SOURCE, "/roman/saga"), new SheetAddressRequest(SOURCE, " /roman/conte "),
                new SheetAddressRequest(SOURCE, "/roman/inconnu"), new SheetAddressRequest("ailleurs", "/roman/saga"),
                new SheetAddressRequest(SOURCE, "/roman/saga"))));

        assertThat(known).containsExactly(
                new SheetLookupResponse(SOURCE, "/roman/saga", saga.novelId(), saga.id(), 4.5, 2, 1),
                new SheetLookupResponse(SOURCE, "/roman/conte", tale.novelId(), tale.id(), 0, 0, 0));
    }

    private static SheetReportRequest sheet(String address, String title) {
        return new SheetReportRequest(SOURCE, address, "fr", title, null, null, null, null, null, List.of());
    }

    /** A novel the ingestion stored from the source. */
    private void imported(String source) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO novels (slug, title, author, description, status, source, source_id, source_slug,
                                            created_at, updated_at)
                        VALUES ('imported', 'Imported', 'Author', '', 'ONGOING', :source, 1, 'imported', now(), now())
                        """)
                .setParameter("source", source)
                .executeUpdate();
    }

    /** The ingestion took the work of the edition as the novel it imports from the source. */
    private void adopted(EditionResponse edition) {
        entities.getEntityManager()
                .createNativeQuery(
                        "UPDATE novels SET source = :source, source_id = 2, source_slug = 'saga' WHERE id = :id")
                .setParameter("source", SOURCE)
                .setParameter("id", edition.novelId())
                .executeUpdate();
    }

    /** A chapter a report stored in the edition, without its text. */
    private void reportedChapter(EditionResponse edition) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO chapters (novel_id, edition_id, chapter_number, title, content, address, created_at,
                                              updated_at)
                        VALUES (:novelId, :editionId, 1, 'One', '', '/roman/saga/1', now(), now())
                        """)
                .setParameter("novelId", edition.novelId())
                .setParameter("editionId", edition.id())
                .executeUpdate();
    }

    /**
     * The fields of the sheet were written long enough ago for a report to write them again; the next report reads
     * the rows as the database holds them.
     */
    private void dueForRewrite(EditionResponse edition) {
        entities.getEntityManager()
                .createNativeQuery("UPDATE novel_editions SET last_reported_at = NULL WHERE id = :id")
                .setParameter("id", edition.id())
                .executeUpdate();
        entities.flush();
        entities.clear();
    }

    private Object titleOf(EditionResponse edition) {
        return entities.getEntityManager().createNativeQuery("SELECT title FROM novels WHERE id = :id")
                .setParameter("id", edition.novelId())
                .getSingleResult();
    }

    private Object slugOf(EditionResponse edition) {
        return entities.getEntityManager().createNativeQuery("SELECT slug FROM novels WHERE id = :id")
                .setParameter("id", edition.novelId())
                .getSingleResult();
    }

    private void rate(long userId, long novelId, int rating) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO review (user_id, novel_id, rating, created_at, updated_at)
                        VALUES (:userId, :novelId, :rating, now(), now())
                        """)
                .setParameter("userId", userId)
                .setParameter("novelId", novelId)
                .setParameter("rating", rating)
                .executeUpdate();
    }

    private void follow(long userId, EditionResponse edition) {
        entities.getEntityManager()
                .createNativeQuery("""
                        INSERT INTO library_entry (user_id, novel_id, edition_id, status, added_at)
                        VALUES (:userId, :novelId, :editionId, 'READING', now())
                        """)
                .setParameter("userId", userId)
                .setParameter("novelId", edition.novelId())
                .setParameter("editionId", edition.id())
                .executeUpdate();
    }
}
