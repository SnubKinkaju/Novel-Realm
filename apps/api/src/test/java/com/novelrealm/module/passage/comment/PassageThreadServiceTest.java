package com.novelrealm.module.passage.comment;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.Mockito.mock;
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
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.platform.web.ApiException;

class PassageThreadServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final String SEPARATOR = ChapterCatalogService.hashBlock("***");
    /** A member the reader blocked: the query leaves their comments out, and the tallies their feedback. */
    private static final HiddenMembersProjection HIDDEN = new HiddenMembersProjection(Set.of(77L));

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageCommentResponseService responses = mock(PassageCommentResponseService.class);
    private final PassageThreadService service = new PassageThreadService(
            annotationRepository, new PassageAnchorService(chapterCatalog), userDirectory, responses);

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

        assertThat(service.thread(EMAIL, CHAPTER_ID, 0)).isSameAs(thread);
    }

    @Test
    void refusesABlockOutsideTheChapter() {
        assertThatThrownBy(() -> service.thread(EMAIL, CHAPTER_ID, 3))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(PassageErrorKind.PASSAGE_NOT_IN_CHAPTER);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    private static PassageAnnotationEntity comment(long id, int blockIndex) {
        PassageAnnotationEntity comment = PassageAnnotationEntity.comment(
                8L, new Anchor(CHAPTER_ID, blockIndex, SEPARATOR), null, "Text");
        ReflectionTestUtils.setField(comment, "id", id);

        return comment;
    }
}
