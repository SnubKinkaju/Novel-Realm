package com.novelrealm.module.passage.activity;

import static org.assertj.core.api.Assertions.assertThat;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.never;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.Collection;
import java.util.List;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;

import com.novelrealm.module.account.directory.HiddenMembersProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.discussion.reaction.EmojiTallyResponse;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository;
import com.novelrealm.module.passage.annotation.PassageAnnotationRepository.ReactionTallyProjection;
import com.novelrealm.module.passage.annotation.PassageHashValidator;
import com.novelrealm.module.passage.annotation.PassageProperties;

/**
 * The reactions of a member reading a chapter on its site, whose text the server holds not, or holds as it was before
 * the site moved or edited it: the app removes a reaction by the anchor it was stored with, and adds one with the
 * anchor of the text the member reads.
 */
class PassageActivityServiceSiteTextTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 3L;
    private static final long SITE_CHAPTER_ID = 4L;
    private static final long HELD_CHAPTER_ID = 5L;
    private static final String HEART = "❤️";
    private static final String BEFORE = ChapterCatalogService.hashBlock("Before.");
    private static final String TYPO = ChapterCatalogService.hashBlock("She waved, smilling.");
    private static final String FIXED = ChapterCatalogService.hashBlock("She waved, smiling.");
    private static final String AFTER = ChapterCatalogService.hashBlock("After.");
    private static final Collection<Long> NOBODY = HiddenMembersProjection.none().asParameter();

    private final PassageAnnotationRepository annotationRepository = mock(PassageAnnotationRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final PassageHashValidator hashValidator = new PassageHashValidator(new PassageProperties(true, false));
    private final PassageActivityService service = new PassageActivityService(
            annotationRepository, new PassageAnchorService(chapterCatalog, hashValidator), userDirectory);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(userDirectory.hiddenFrom(READER_ID)).thenReturn(HiddenMembersProjection.none());
        when(chapterCatalog.requireContent(SITE_CHAPTER_ID)).thenReturn("");
        when(chapterCatalog.requireContent(HELD_CHAPTER_ID)).thenReturn("Before.\nShe waved, smilling.\nAfter.");
    }

    @Test
    void removesTheReactionOfAParagraphTheSiteEditedByTheAnchorItWasStoredWith() {
        Anchor stored = new Anchor(SITE_CHAPTER_ID, 12, TYPO, BEFORE, AFTER);
        PassageAnnotationEntity mine = PassageAnnotationEntity.reaction(READER_ID, stored, HEART);
        when(annotationRepository.findReactions(stored, READER_ID)).thenReturn(List.of(mine));
        when(annotationRepository.tallyReactions(SITE_CHAPTER_ID, READER_ID, NOBODY))
                .thenReturn(List.of(reactions(stored, 2, false)));

        PassageReactionResponse response = service.react(EMAIL, SITE_CHAPTER_ID, request(stored));

        verify(annotationRepository).deleteAll(List.of(mine));
        verify(annotationRepository, never()).save(any());
        assertThat(response.myReactions()).isEmpty();
        assertThat(response.reactions()).containsExactly(new EmojiTallyResponse(HEART, 2));
    }

    @Test
    void addsTheReactionOfTheParagraphAsTheSiteNowHasItBesideTheOneOfItsFormerText() {
        Anchor former = new Anchor(SITE_CHAPTER_ID, 12, TYPO, BEFORE, AFTER);
        Anchor current = new Anchor(SITE_CHAPTER_ID, 12, FIXED, BEFORE, AFTER);
        when(annotationRepository.findReactions(current, READER_ID)).thenReturn(List.of());
        when(annotationRepository.tallyReactions(SITE_CHAPTER_ID, READER_ID, NOBODY))
                .thenReturn(List.of(reactions(former, 3, false), reactions(current, 1, true)));

        PassageReactionResponse response = service.react(EMAIL, SITE_CHAPTER_ID, request(current));

        verify(annotationRepository).save(any());
        assertThat(response.myReactions()).containsExactly(HEART);
        assertThat(response.reactions()).containsExactly(new EmojiTallyResponse(HEART, 1));
    }

    @Test
    void answersWithTheReactionAddedOnATextTheSiteMovedSinceTheServerTookIt() {
        Anchor shifted = new Anchor(HELD_CHAPTER_ID, 2, TYPO, BEFORE, AFTER);
        ArgumentCaptor<PassageAnnotationEntity> saved = ArgumentCaptor.forClass(PassageAnnotationEntity.class);
        when(annotationRepository.findReactions(shifted, READER_ID)).thenReturn(List.of());
        when(annotationRepository.tallyReactions(HELD_CHAPTER_ID, READER_ID, NOBODY))
                .thenReturn(List.of(reactions(shifted, 1, true)));

        PassageReactionResponse response = service.react(EMAIL, HELD_CHAPTER_ID, request(shifted));

        verify(annotationRepository).save(saved.capture());
        assertThat(saved.getValue().anchor()).isEqualTo(shifted);
        assertThat(response.myReactions()).containsExactly(HEART);
        assertThat(hashValidator.drifts()).isEqualTo(1);
    }

    @Test
    void addsTheReactionOfALineOfARunOfIdenticalLinesWithoutRemovingTheOneOnAnotherLine() {
        String ding = ChapterCatalogService.hashBlock("[Ding!]");
        Anchor third = new Anchor(SITE_CHAPTER_ID, 3, ding, ding, ding);
        Anchor first = new Anchor(SITE_CHAPTER_ID, 1, ding, ding, ding);
        when(annotationRepository.findReactions(first, READER_ID))
                .thenReturn(List.of(PassageAnnotationEntity.reaction(READER_ID, third, HEART)));
        when(annotationRepository.tallyReactions(SITE_CHAPTER_ID, READER_ID, NOBODY))
                .thenReturn(List.of(reactions(first, 1, true), reactions(third, 1, true)));

        PassageReactionResponse response = service.react(EMAIL, SITE_CHAPTER_ID, request(first));

        verify(annotationRepository).save(any());
        verify(annotationRepository, never()).deleteAll(any());
        assertThat(response.reactions()).containsExactly(new EmojiTallyResponse(HEART, 1));
    }

    @Test
    void comparesNothingWhenItRemovesAReactionOfAnotherText() {
        Anchor rewritten = new Anchor(HELD_CHAPTER_ID, 1, FIXED, BEFORE, AFTER);
        when(annotationRepository.findReactions(rewritten, READER_ID))
                .thenReturn(List.of(PassageAnnotationEntity.reaction(READER_ID, rewritten, HEART)));

        service.react(EMAIL, HELD_CHAPTER_ID, request(rewritten));

        verify(annotationRepository).deleteAll(any());
        assertThat(hashValidator.mismatches()).isZero();
        assertThat(hashValidator.drifts()).isZero();
    }

    private static ReactToPassageRequest request(Anchor anchor) {
        return new ReactToPassageRequest(anchor.blockIndex(), HEART, anchor.textHash(), anchor.prevHash(),
                anchor.nextHash());
    }

    private static ReactionTallyProjection reactions(Anchor anchor, long total, boolean mine) {
        return new ReactionTallyProjection() {
            @Override
            public int getBlockIndex() {
                return anchor.blockIndex();
            }

            @Override
            public String getTextHash() {
                return anchor.textHash();
            }

            @Override
            public @Nullable String getPrevHash() {
                return anchor.prevHash();
            }

            @Override
            public @Nullable String getNextHash() {
                return anchor.nextHash();
            }

            @Override
            public String getEmoji() {
                return HEART;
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
