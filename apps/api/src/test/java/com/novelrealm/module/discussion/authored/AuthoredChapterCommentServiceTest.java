package com.novelrealm.module.discussion.authored;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;

class AuthoredChapterCommentServiceTest {

    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;

    private final ChapterCommentRepository commentRepository = mock(ChapterCommentRepository.class);
    private final AuthoredChapterCommentService service = new AuthoredChapterCommentService(commentRepository);

    @Test
    void givesTheLatestCommentsOfTheReaderAndTellsTheReplies() {
        ChapterCommentEntity root = new ChapterCommentEntity(CHAPTER_ID, 8L, null, "Root");
        ChapterCommentEntity reply = new ChapterCommentEntity(CHAPTER_ID, READER_ID, root, "Reply");
        ReflectionTestUtils.setField(reply, "id", 11L);
        when(commentRepository.findByUserIdAndDeletedAtIsNullOrderByCreatedAtDesc(READER_ID, PageRequest.of(0, 5)))
                .thenReturn(List.of(reply));

        List<AuthoredChapterCommentProjection> latest = service.latest(READER_ID, 5);

        assertThat(latest).singleElement().satisfies(comment -> {
            assertThat(comment.id()).isEqualTo(11L);
            assertThat(comment.body()).isEqualTo("Reply");
            assertThat(comment.reply()).isTrue();
            assertThat(comment.chapterId()).isEqualTo(CHAPTER_ID);
        });
    }

    @Test
    void countsTheCommentsOfTheReaderThatAreNotDeleted() {
        when(commentRepository.countByUserIdAndDeletedAtIsNull(READER_ID)).thenReturn(4L);

        assertThat(service.count(READER_ID)).isEqualTo(4L);
    }
}
