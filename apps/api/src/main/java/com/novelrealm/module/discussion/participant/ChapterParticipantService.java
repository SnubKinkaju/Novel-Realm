package com.novelrealm.module.discussion.participant;

import java.util.ArrayList;
import java.util.List;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.data.domain.PageRequest;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.discussion.comment.ChapterCommentEntity;
import com.novelrealm.module.discussion.comment.ChapterCommentRepository;
import com.novelrealm.module.discussion.mention.ConversationRole;
import com.novelrealm.module.discussion.mention.MentionSuggestionResponse;
import com.novelrealm.module.discussion.mention.MentionSuggestionService;
import com.novelrealm.module.discussion.mention.ParticipantProjection;

@Service
class ChapterParticipantService {

    private static final int MAX_COMMENTERS = 50;

    private final ChapterCommentRepository commentRepository;
    private final ChapterCatalogService chapterCatalog;
    private final UserDirectoryService userDirectory;
    private final MentionSuggestionService mentionSuggestions;

    ChapterParticipantService(
            ChapterCommentRepository commentRepository,
            ChapterCatalogService chapterCatalog,
            UserDirectoryService userDirectory,
            MentionSuggestionService mentionSuggestions) {
        this.commentRepository = commentRepository;
        this.chapterCatalog = chapterCatalog;
        this.userDirectory = userDirectory;
        this.mentionSuggestions = mentionSuggestions;
    }

    /** A stale reply target loses its ranking boost. The chapter can still supply suggestions. */
    @Transactional(readOnly = true)
    List<MentionSuggestionResponse> suggest(
            String email, Long chapterId, @Nullable String query, @Nullable Long replyToId) {
        chapterCatalog.requireChapter(chapterId);

        Long requesterId = userDirectory.requireIdByEmail(email);

        return mentionSuggestions.suggest(requesterId, query, participants(chapterId, replyToId));
    }

    private List<ParticipantProjection> participants(Long chapterId, @Nullable Long replyToId) {
        List<ParticipantProjection> participants = new ArrayList<>();

        answered(chapterId, replyToId).ifPresent(answered -> {
            participants.add(new ParticipantProjection(answered.getUserId(), ConversationRole.REPLIED_AUTHOR));
            participants.addAll(threadOf(answered));
        });
        commentRepository.findCommenterIds(chapterId, PageRequest.of(0, MAX_COMMENTERS)).forEach(userId ->
                participants.add(new ParticipantProjection(userId, ConversationRole.CHAPTER_COMMENTER)));
        return participants;
    }

    private Optional<ChapterCommentEntity> answered(Long chapterId, @Nullable Long replyToId) {
        if (replyToId == null) {
            return Optional.empty();
        }

        return commentRepository.findById(replyToId)
                .filter(comment -> comment.getChapterId().equals(chapterId) && !comment.isDeleted());
    }

    private List<ParticipantProjection> threadOf(ChapterCommentEntity answered) {
        ChapterCommentEntity root = answered.isRoot() ? answered : answered.getParent();
        List<ChapterCommentEntity> messages = new ArrayList<>(commentRepository.findRepliesOf(List.of(root.getId())));

        if (!root.isDeleted()) {
            messages.addFirst(root);
        }

        return messages.reversed().stream()
                .map(message -> new ParticipantProjection(message.getUserId(), ConversationRole.THREAD_PARTICIPANT))
                .toList();
    }
}
