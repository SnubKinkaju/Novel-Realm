package com.novelrealm.module.passage.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.inOrder;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;
import java.util.Map;

import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.mockito.InOrder;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.discussion.message.DiscussionErrorKind;
import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.CommentTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.ReactionTallyProjection;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.platform.web.ApiException;

class PassageActivityServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long CHAPTER_ID = 4L;
    private static final String HEART = "❤️";
    private static final String FIRE = "🔥";
    /** The heart as stored before the emojis were qualified, without its emoji presentation selector. */
    private static final String BARE_HEART = "\u2764";
    private static final String MOVED_HASH = ChapterCatalogService.hashBlock("Moved line");
    /** A chapter whose first and last blocks hold the same text, as scene separators do. */
    private static final long TWIN_CHAPTER_ID = 5L;
    private static final String TWIN_HASH = ChapterCatalogService.hashBlock("Twin line");
    private static final Collection<Long> NOBODY = HiddenMembersProjection.none().asParameter();

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageActivityService service =
            new PassageActivityService(annotationRepository, new PassageAnchorService(chapterCatalog), userDirectory);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(userDirectory.hiddenFrom(READER_ID)).thenReturn(HiddenMembersProjection.none());
        when(chapterCatalog.requireContent(CHAPTER_ID)).thenReturn("Opening line\nMoved line");
        when(chapterCatalog.requireContent(TWIN_CHAPTER_ID)).thenReturn("Twin line\nOther line\nTwin line");
    }

    @Test
    void placesTheActivityOnTheCurrentBlocksAndCountsTheOrphanedComments() {
        when(annotationRepository.tallyComments(CHAPTER_ID, NOBODY)).thenReturn(List.of(
                comments(0, MOVED_HASH, 2), comments(1, ChapterCatalogService.hashBlock("Gone line"), 3)));
        when(annotationRepository.tallyReactions(CHAPTER_ID, READER_ID, NOBODY)).thenReturn(List.of(
                reactionsOnTheMovedLine(FIRE, 1, false), reactionsOnTheMovedLine(HEART, 4, true)));

        ChapterActivityResponse activity = service.activity(EMAIL, CHAPTER_ID);

        assertThat(activity.orphanedComments()).isEqualTo(3);
        assertThat(activity.blocks()).containsExactly(new BlockActivityResponse(
                1, 2, List.of(new EmojiTallyResponse(HEART, 4), new EmojiTallyResponse(FIRE, 1)), List.of(HEART)));
    }

    @Test
    void putsAnEmojiTheReaderHadNotPutOnTheBlock() {
        Anchor anchor = new Anchor(CHAPTER_ID, 1, MOVED_HASH);
        when(annotationRepository.findReactions(anchor, READER_ID)).thenReturn(List.of());
        when(annotationRepository.tallyReactions(CHAPTER_ID, READER_ID, NOBODY))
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
        when(annotationRepository.findReactions(any(), any())).thenReturn(List.of(existing));

        PassageReactionResponse response = service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        verify(annotationRepository).deleteAll(List.of(existing));
        verify(annotationRepository, never()).save(any());
        assertThat(response.reactions()).isEmpty();
    }

    @Test
    void putsTheEmojiOnABlockWhoseTwinAlreadyHoldsIt() {
        PassageAnnotationEntity onTheFirstTwin = PassageAnnotationEntity.reaction(
                READER_ID, new Anchor(TWIN_CHAPTER_ID, 0, TWIN_HASH), FIRE);
        when(annotationRepository.findReactions(any(), any())).thenReturn(List.of(onTheFirstTwin));
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);

        service.react(EMAIL, TWIN_CHAPTER_ID, new ReactToPassageRequest(2, FIRE));

        verify(annotationRepository).save(saved.capture());
        verify(annotationRepository, never()).deleteAll(any());
        assertThat(saved.getValue().anchor()).isEqualTo(new Anchor(TWIN_CHAPTER_ID, 2, TWIN_HASH));
    }

    @Test
    void removesEveryReactionOfTheReaderThatResolvesToTheBlock() {
        PassageAnnotationEntity stored = PassageAnnotationEntity.reaction(
                READER_ID, new Anchor(TWIN_CHAPTER_ID, 0, TWIN_HASH), FIRE);
        PassageAnnotationEntity storedBeforeAnIngestion = PassageAnnotationEntity.reaction(
                READER_ID, new Anchor(TWIN_CHAPTER_ID, 1, TWIN_HASH), FIRE);
        when(annotationRepository.findReactions(any(), any()))
                .thenReturn(List.of(stored, storedBeforeAnIngestion));

        service.react(EMAIL, TWIN_CHAPTER_ID, new ReactToPassageRequest(0, FIRE));

        verify(annotationRepository).deleteAll(List.of(stored, storedBeforeAnIngestion));
        verify(annotationRepository, never()).save(any());
    }

    @Test
    void locksTheReaderBeforeLookingForTheReaction() {
        Anchor anchor = new Anchor(CHAPTER_ID, 1, MOVED_HASH);
        InOrder order = inOrder(userDirectory, annotationRepository);

        service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        order.verify(userDirectory).lockWriter(READER_ID);
        order.verify(annotationRepository).findReactions(anchor, READER_ID);
        order.verify(annotationRepository).save(any());
    }

    @Test
    void listsAnEmojiOfTheReaderOnceWhenTwoOfItsAnchorsResolveToTheBlock() {
        when(annotationRepository.tallyComments(TWIN_CHAPTER_ID, NOBODY)).thenReturn(List.of());
        when(annotationRepository.tallyReactions(TWIN_CHAPTER_ID, READER_ID, NOBODY)).thenReturn(List.of(
                reactions(0, TWIN_HASH, FIRE, 1, true), reactions(1, TWIN_HASH, FIRE, 1, true)));

        ChapterActivityResponse activity = service.activity(EMAIL, TWIN_CHAPTER_ID);

        assertThat(activity.blocks()).containsExactly(new BlockActivityResponse(
                0, 0, List.of(new EmojiTallyResponse(FIRE, 2)), List.of(FIRE)));
    }

    @Test
    void leavesAnotherEmojiOfTheReaderOnTheBlock() {
        Anchor anchor = new Anchor(CHAPTER_ID, 1, MOVED_HASH);
        when(annotationRepository.findReactions(anchor, READER_ID))
                .thenReturn(List.of(PassageAnnotationEntity.reaction(READER_ID, anchor, FIRE)));

        service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        verify(annotationRepository).save(any());
        verify(annotationRepository, never()).deleteAll(any());
    }

    @Test
    void removesTheEmojiTheReaderStoredWithoutItsPresentationSelector() {
        PassageAnnotationEntity storedBare = PassageAnnotationEntity.reaction(
                READER_ID, new Anchor(CHAPTER_ID, 1, MOVED_HASH), BARE_HEART);
        when(annotationRepository.findReactions(any(), any())).thenReturn(List.of(storedBare));

        service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, HEART));

        verify(annotationRepository).deleteAll(List.of(storedBare));
        verify(annotationRepository, never()).save(any());
    }

    @Test
    void countsTheBareAndTheQualifiedFormsOfAnEmojiAsOne() {
        when(annotationRepository.tallyComments(CHAPTER_ID, NOBODY)).thenReturn(List.of());
        when(annotationRepository.tallyReactions(CHAPTER_ID, READER_ID, NOBODY)).thenReturn(List.of(
                reactionsOnTheMovedLine(BARE_HEART, 1, true), reactionsOnTheMovedLine(HEART, 2, false)));

        ChapterActivityResponse activity = service.activity(EMAIL, CHAPTER_ID);

        assertThat(activity.blocks()).containsExactly(new BlockActivityResponse(
                1, 0, List.of(new EmojiTallyResponse(HEART, 3)), List.of(HEART)));
    }

    @Test
    void refusesAReactionThatIsNotAnEmoji() {
        assertThatThrownBy(() -> service.react(EMAIL, CHAPTER_ID, new ReactToPassageRequest(1, "nice")))
                .isInstanceOfSatisfying(ApiException.class, error -> {
                    assertThat(error.code()).isEqualTo(DiscussionErrorKind.INVALID_EMOJI);
                    assertThat(error.args()).isEqualTo(Map.of());
                });
    }

    private static CommentTallyProjection comments(int blockIndex, String textHash, long total) {
        return new CommentTallyProjection() {
            @Override
            public int getBlockIndex() {
                return blockIndex;
            }

            @Override
            public String getTextHash() {
                return textHash;
            }

            @Override
            public long getTotal() {
                return total;
            }
        };
    }

    /** Reactions stored when the moved line was the first block. */
    private static ReactionTallyProjection reactionsOnTheMovedLine(String emoji, long total, boolean mine) {
        return reactions(0, MOVED_HASH, emoji, total, mine);
    }

    private static ReactionTallyProjection reactions(
            int blockIndex, String textHash, String emoji, long total, boolean mine) {
        return new ReactionTallyProjection() {
            @Override
            public int getBlockIndex() {
                return blockIndex;
            }

            @Override
            public String getTextHash() {
                return textHash;
            }

            @Override
            public String getEmoji() {
                return emoji;
            }

            @Override
            public long getTotal() {
                return total;
            }

            @Override
            public long getMine() {
                return mine ? 1 : 0;
            }
        };
    }
}
