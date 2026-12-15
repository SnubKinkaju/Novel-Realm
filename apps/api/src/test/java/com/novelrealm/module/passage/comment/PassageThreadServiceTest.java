package com.novelrealm.module.passage.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.anyLong;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.passage.annotation.AnchorRequest;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.module.passage.annotation.PassageHashValidator;
import com.novelrealm.module.passage.annotation.PassageProperties;
import com.novelrealm.platform.web.ApiException;

class PassageThreadServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final String SEPARATOR = ChapterCatalogService.hashBlock("***");
    private static final String TEXT = ChapterCatalogService.hashBlock("Text");
    /** A member the reader blocked: the query leaves their comments out, and the tallies their feedback. */
    private static final HiddenMembersProjection HIDDEN = new HiddenMembersProjection(Set.of(77L));

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageCommentResponseService responses = mock(PassageCommentResponseService.class);
    private final PassageThreadService service = new PassageThreadService(annotationRepository,
            new PassageAnchorService(chapterCatalog, new PassageHashValidator(new PassageProperties(true, false))),
            userDirectory, responses);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(userDirectory.hiddenFrom(READER_ID)).thenReturn(HIDDEN);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("***\nText\n***");
    }

    @Test
    void leavesOutTheThreadOfAnIdenticalBlockElsewhereInTheChapter() {
        PassageAnnotationEntity root = comment(10L, 0);
        PassageAnnotationEntity otherSeparator = comment(12L, 2);
        when(annotationRepository.findThread(CHAPTER_ID, SEPARATOR, HIDDEN.asParameter()))
                .thenReturn(List.of(root, otherSeparator));
        List<PassageCommentResponse> thread = List.of(new PassageCommentResponse(
                10L, 8L, "writer", null, "Text", false, false, Instant.EPOCH, List.of(), null, null,
                null, null, null, List.of(), List.of(), 0L, 0L, 0, List.of()));
        when(responses.threads(List.of(root), READER_ID, HIDDEN)).thenReturn(thread);

        assertThat(service.thread(EMAIL, CHAPTER_ID, AnchorRequest.unhashed(0))).isSameAs(thread);
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> service.thread(EMAIL, CHAPTER_ID, AnchorRequest.unhashed(3)))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    @Test
    void findsTheThreadOfTheHashesTheAppNamesWithoutReadingTheText() {
        PassageAnnotationEntity first = comment(new Anchor(CHAPTER_ID, 0, SEPARATOR, null, TEXT), 10L);
        PassageAnnotationEntity last = comment(new Anchor(CHAPTER_ID, 2, SEPARATOR, TEXT, null), 12L);
        PassageAnnotationEntity writtenBefore = comment(new Anchor(CHAPTER_ID, 2, SEPARATOR, null, null), 14L);
        when(annotationRepository.findThread(CHAPTER_ID, SEPARATOR, HIDDEN.asParameter()))
                .thenReturn(List.of(first, last, writtenBefore));

        List<PassageAnnotationEntity> atTheStart =
                service.commentsOf(CHAPTER_ID, new AnchorRequest(0, SEPARATOR, null, TEXT), HIDDEN);
        List<PassageAnnotationEntity> atTheEnd =
                service.commentsOf(CHAPTER_ID, new AnchorRequest(2, SEPARATOR, TEXT, null), HIDDEN);

        assertThat(atTheStart).containsExactly(first);
        assertThat(atTheEnd).containsExactly(last, writtenBefore);
        verify(chapterCatalog, never()).requireContent(anyLong());
    }

    @Test
    void tellsApartTheThreadsOfARunOfIdenticalLinesByTheIndexTheyWereWrittenAt() {
        String ding = ChapterCatalogService.hashBlock("[Ding!]");
        PassageAnnotationEntity second = comment(new Anchor(CHAPTER_ID, 1, ding, ding, ding), 10L);
        PassageAnnotationEntity third = comment(new Anchor(CHAPTER_ID, 2, ding, ding, ding), 12L);
        when(annotationRepository.findThread(CHAPTER_ID, ding, HIDDEN.asParameter()))
                .thenReturn(List.of(second, third));

        List<PassageAnnotationEntity> ofTheSecond =
                service.commentsOf(CHAPTER_ID, new AnchorRequest(1, ding, ding, ding), HIDDEN);
        List<PassageAnnotationEntity> ofTheThird =
                service.commentsOf(CHAPTER_ID, new AnchorRequest(2, ding, ding, ding), HIDDEN);

        assertThat(ofTheSecond).containsExactly(second);
        assertThat(ofTheThird).containsExactly(third);
    }

    private static PassageAnnotationEntity comment(long id, int blockIndex) {
        return comment(new Anchor(CHAPTER_ID, blockIndex, SEPARATOR, null, null), id);
    }

    private static PassageAnnotationEntity comment(Anchor anchor, long id) {
        PassageAnnotationEntity comment = PassageAnnotationEntity.comment(8L, anchor, null, "Text");
        ReflectionTestUtils.setField(comment, "id", id);

        return comment;
    }
}
