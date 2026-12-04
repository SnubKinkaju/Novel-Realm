package com.novelrealm.module.passage.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;
import com.novelrealm.module.passage.annotation.InvalidPassageException;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.CommentTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.ReactionTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;

class PassageActivityServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final String HEART = "❤️";
    private static final String FIRE = "🔥";
    private static final String MOVED_HASH = ChapterCatalogService.hashBlock("Moved line");

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageActivityService service =
            new PassageActivityService(annotationRepository, new PassageAnchorService(chapterCatalog), userDirectory);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("Opening line\nMoved line");
    }

    @Test
    void placesTheActivityOnTheCurrentBlocksAndCountsTheOrphanedComments() {
        when(annotationRepository.tallyComments(CHAPTER_ID)).thenReturn(List.of(
                comments(0, MOVED_HASH, 2), comments(1, ChapterCatalogService.hashBlock("Gone line"), 3)));
        when(annotationRepository.tallyReactions(CHAPTER_ID, READER_ID)).thenReturn(List.of(
                reactionsOnTheMovedLine(FIRE, 1, false), reactionsOnTheMovedLine(HEART, 4, true)));

        ChapterActivityResponse activity = service.activity(EMAIL, CHAPTER_ID);

        assertThat(activity.orphanedComments()).isEqualTo(3);
        assertThat(activity.blocks()).containsExactly(new BlockActivityResponse(
                1, 2, List.of(new EmojiTallyResponse(HEART, 4), new EmojiTallyResponse(FIRE, 1)), List.of(HEART)));
    }

    @Test
    void putsAnEmojiTheReaderHadNotPutOnTheBlock() {
        Anchor anchor = new Anchor(CHAPTER_ID, 1, MOVED_HASH);
        when(annotationRepository.findReaction(anchor, READER_ID, HEART)).thenReturn(Optional.empty());
        when(annotationRepository.tallyReactions(CHAPTER_ID, READER_ID))
                .thenReturn(List.of(reactionsOnTheMovedLine(HEART, 1, true)));
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        PassageReactionResponse response = service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        verify(annotationRepository).save(saved.capture());
        assertThat(saved.getValue().anchor()).isEqualTo(anchor);
        assertThat(saved.getValue().getEmoji()).isEqualTo(HEART);
        assertThat(response).isEqualTo(
                new PassageReactionResponse(1, List.of(HEART), List.of(new EmojiTallyResponse(HEART, 1))));
    }

    @Test
    void removesAnEmojiTheReaderHadAlreadyPutOnTheBlock() {
        PassageAnnotationEntity existing = PassageAnnotationEntity.reaction(
                READER_ID, new Anchor(CHAPTER_ID, 1, MOVED_HASH), HEART);
        when(annotationRepository.findReaction(any(), any(), any())).thenReturn(Optional.of(existing));

        PassageReactionResponse response = service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        verify(annotationRepository).delete(existing);
        verify(annotationRepository, never()).save(any());
        assertThat(response.reactions()).isEmpty();
    }

    @Test
    void refusesAReactionThatIsNotAnEmoji() {
        assertThatThrownBy(() -> service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, "nice")))
                .isInstanceOf(InvalidPassageException.class)
                .hasMessage("Ce n'est pas un emoji valide");
    }

    private static CommentTallyProjection comments(int blockIndex, String textHash, long total) {
        return new CommentTallyProjection() {
            public int getBlockIndex() {
                return blockIndex;
            }

            public String getTextHash() {
                return textHash;
            }

            public long getTotal() {
                return total;
            }
        };
    }

    /** Reactions stored when the moved line was the first block. */
    private static ReactionTallyProjection reactionsOnTheMovedLine(String emoji, long total, boolean mine) {
        return new ReactionTallyProjection() {
            public int getBlockIndex() {
                return 0;
            }

            public String getTextHash() {
                return MOVED_HASH;
            }

            public String getEmoji() {
                return emoji;
            }

            public long getTotal() {
                return total;
            }

            public long getMine() {
                return mine ? 1 : 0;
            }
        };
    }
}
