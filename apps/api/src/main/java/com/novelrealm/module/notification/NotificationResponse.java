package com.novelrealm.module.notification;

import java.time.Instant;

import com.novelrealm.module.discussion.message.SourceKind;

/**
 * A line of the bell, with what it shows and where it leads. The actor, novel and chapter fields are null when the
 * account or the novel is gone: the notification stays readable, only less clickable.
 *
 * @param commentKind whether the discussion is under the chapter or on a passage
 * @param blockIndex the passage as displayed when the event happened; null under a chapter
 * @param excerpt the beginning of the message, frozen when the notification was created
 */
public record NotificationResponse(
        Long id,
        NotificationType type,
        Long actorId,
        String actorPseudo,
        String actorAvatarUrl,
        Long novelId,
        String novelTitle,
        String novelCoverUrl,
        Long chapterId,
        Integer chapterNumber,
        String chapterTitle,
        SourceKind commentKind,
        Long commentId,
        Integer blockIndex,
        String excerpt,
        boolean read,
        Instant createdAt
) {}
