package com.novelrealm.module.discussion.participant;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.ArgumentMatchers.eq;
import static org.mockito.ArgumentMatchers.isNull;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.verifyNoInteractions;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.Test;
import org.mockito.ArgumentCaptor;
import org.springframework.data.domain.Pageable;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterNotFoundException;
import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;
import com.novelrealm.module.discussion.mention.ConversationRole;
import com.novelrealm.module.discussion.mention.MentionSuggestionResponse;
import com.novelrealm.module.discussion.mention.MentionSuggestionService;
import com.novelrealm.module.discussion.mention.ParticipantProjection;

class ChapterParticipantServiceTest {

    private static final String EMAIL = "reader@example.com";
    private static final long READER_ID = 1L;
    private static final long CHAPTER_ID = 4L;
    private static final long OTHER_CHAPTER_ID = 5L;

    private final ChapterCommentRepository commentRepository = mock(ChapterCommentRepository.class);
    private final ChapterCatalogService chapterCatalog = mock(ChapterCatalogService.class);
    private final UserDirectoryService userDirectory = mock(UserDirectoryService.class);
    private final MentionSuggestionService mentionSuggestions = mock(MentionSuggestionService.class);
    private final ChapterParticipantService service =
            new ChapterParticipantService(commentRepository, chapterCatalog, userDirectory, mentionSuggestions);

    @SuppressWarnings("unchecked")
    private final ArgumentCaptor<List<ParticipantProjection>> participants = ArgumentCaptor.forClass(List.class);

    @BeforeEach
    void signIn() {
        when(userDirectory.requireIdByEmail(EMAIL)).thenReturn(READER_ID);
        when(commentRepository.findCommenterIds(eq(CHAPTER_ID), any(Pageable.class))).thenReturn(List.of(30L, 20L));
    }

    @Test
    void theAuthorAnsweredComesFirstThenTheThreadTheLatestFirstThenTheCommentersOfTheChapter() {
        ChapterCommentEntity root = comment(10L, 20L, CHAPTER_ID, null);
        ChapterCommentEntity answered = comment(11L, 21L, CHAPTER_ID, root);
        ChapterCommentEntity latest = comment(12L, 22L, CHAPTER_ID, root);
        when(commentRepository.findById(11L)).thenReturn(Optional.of(answered));
        when(commentRepository.findRepliesOf(List.of(10L))).thenReturn(List.of(answered, latest));
        List<MentionSuggestionResponse> suggestions =
                List.of(new MentionSuggestionResponse(21L, "Answered", null, ConversationRole.REPLIED_AUTHOR));
        when(mentionSuggestions.suggest(eq(READER_ID), eq("an"), participants.capture())).thenReturn(suggestions);

        assertThat(service.suggest(EMAIL, CHAPTER_ID, "an", 11L)).isSameAs(suggestions);
        assertThat(participants.getValue()).containsExactly(
                new ParticipantProjection(21L, ConversationRole.REPLIED_AUTHOR),
                new ParticipantProjection(22L, ConversationRole.THREAD_PARTICIPANT),
                new ParticipantProjection(21L, ConversationRole.THREAD_PARTICIPANT),
                new ParticipantProjection(20L, ConversationRole.THREAD_PARTICIPANT),
                new ParticipantProjection(30L, ConversationRole.CHAPTER_COMMENTER),
                new ParticipantProjection(20L, ConversationRole.CHAPTER_COMMENTER));
    }

    @Test
    void aDeletedRootLeavesItsThreadWithoutItsAuthor() {
        ChapterCommentEntity root = comment(10L, 20L, CHAPTER_ID, null);
        root.softDelete();
        ChapterCommentEntity reply = comment(11L, 21L, CHAPTER_ID, root);
        when(commentRepository.findById(11L)).thenReturn(Optional.of(reply));
        when(commentRepository.findRepliesOf(List.of(10L))).thenReturn(List.of(reply));
        when(mentionSuggestions.suggest(eq(READER_ID), isNull(), participants.capture())).thenReturn(List.of());

        service.suggest(EMAIL, CHAPTER_ID, null, 11L);

        assertThat(participants.getValue()).containsExactly(
                new ParticipantProjection(21L, ConversationRole.REPLIED_AUTHOR),
                new ParticipantProjection(21L, ConversationRole.THREAD_PARTICIPANT),
                new ParticipantProjection(30L, ConversationRole.CHAPTER_COMMENTER),
                new ParticipantProjection(20L, ConversationRole.CHAPTER_COMMENTER));
    }

    @Test
    void anAnsweredMessageOfAnotherChapterOrDeletedOrUnknownOnlyLosesItsPlace() {
        ChapterCommentEntity elsewhere = comment(10L, 40L, OTHER_CHAPTER_ID, null);
        ChapterCommentEntity deleted = comment(11L, 41L, CHAPTER_ID, null);
        deleted.softDelete();
        when(commentRepository.findById(10L)).thenReturn(Optional.of(elsewhere));
        when(commentRepository.findById(11L)).thenReturn(Optional.of(deleted));
        when(commentRepository.findById(12L)).thenReturn(Optional.empty());
        when(mentionSuggestions.suggest(eq(READER_ID), eq(""), participants.capture())).thenReturn(List.of());
        List<ParticipantProjection> commenters = List.of(
                new ParticipantProjection(30L, ConversationRole.CHAPTER_COMMENTER),
                new ParticipantProjection(20L, ConversationRole.CHAPTER_COMMENTER));

        service.suggest(EMAIL, CHAPTER_ID, "", 10L);
        service.suggest(EMAIL, CHAPTER_ID, "", 11L);
        service.suggest(EMAIL, CHAPTER_ID, "", 12L);

        assertThat(participants.getAllValues()).containsOnly(commenters).hasSize(3);
    }

    @Test
    void anUnknownChapterIsNotFound() {
        when(chapterCatalog.requireChapter(9L)).thenThrow(new ChapterNotFoundException(9L));

        assertThatThrownBy(() -> service.suggest(EMAIL, 9L, "an", null)).isInstanceOf(ChapterNotFoundException.class);
        verifyNoInteractions(mentionSuggestions);
    }

    private static ChapterCommentEntity comment(
            long id, long userId, long chapterId, @Nullable ChapterCommentEntity parent) {
        ChapterCommentEntity comment = new ChapterCommentEntity(chapterId, userId, parent, "Text");
        ReflectionTestUtils.setField(comment, "id", id);

        return comment;
    }
}
