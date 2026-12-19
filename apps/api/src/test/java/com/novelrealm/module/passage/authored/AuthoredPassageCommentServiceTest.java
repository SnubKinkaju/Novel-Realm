package com.novelrealm.module.passage.authored;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.when;

import java.util.List;

import org.junit.jupiter.api.Test;
import org.springframework.data.domain.PageRequest;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

class AuthoredPassageCommentServiceTest {

    private static final long READER_ID = 3L;
    private static final Anchor ANCHOR = new Anchor(4L, 2, "hash", null, null);

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final AuthoredPassageCommentService service = new AuthoredPassageCommentService(annotationRepository);

    @Test
    void givesTheLatestCommentsOfTheReaderWithTheirStoredAnchor() {
        PassageAnnotationEntity root = PassageAnnotationEntity.comment(8L, ANCHOR, null, "Root");
        PassageAnnotationEntity reply = PassageAnnotationEntity.comment(READER_ID, ANCHOR, root, "Reply");
        reply.markSpoiler(true);
        ReflectionTestUtils.setField(reply, "id", 11L);
        when(annotationRepository.findByUserIdAndKindAndDeletedAtIsNullOrderByCreatedAtDesc(
                READER_ID, PassageAnnotationKind.COMMENT, PageRequest.of(0, 5))).thenReturn(List.of(reply));

        List<AuthoredPassageCommentProjection> latest = service.latest(READER_ID, 5);

        assertThat(latest).singleElement().satisfies(comment -> {
            assertThat(comment.id()).isEqualTo(11L);
            assertThat(comment.body()).isEqualTo("Reply");
            assertThat(comment.reply()).isTrue();
            assertThat(comment.spoiler()).isTrue();
            assertThat(comment.chapterId()).isEqualTo(4L);
            assertThat(comment.blockIndex()).isEqualTo(2);
            assertThat(comment.textHash()).isEqualTo("hash");
        });
    }

    @Test
    void countsTheCommentsOfTheReader() {
        when(annotationRepository.countByUserIdAndKindAndDeletedAtIsNull(READER_ID, PassageAnnotationKind.COMMENT)).thenReturn(4L);

        assertThat(service.count(READER_ID)).isEqualTo(4L);
    }
}
