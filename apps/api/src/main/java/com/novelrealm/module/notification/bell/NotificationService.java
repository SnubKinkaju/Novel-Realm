package com.novelrealm.module.notification.bell;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.data.domain.Page;
import org.springframework.data.domain.PageRequest;
import org.springframework.data.domain.Pageable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserCardProjection;
import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.notification.bell.NotificationRepository.ChapterTitleProjection;

/** The bell of the signed-in user: its pages, its badge, and marking it read. */
@Service
public class NotificationService {

    private static final int MIN_PAGE_SIZE = 1;
    private static final int MAX_PAGE_SIZE = 50;

    private final NotificationRepository notificationRepository;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final ApplicationEventPublisher events;

    NotificationService(
            NotificationRepository notificationRepository,
            UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog,
            ApplicationEventPublisher events) {
        this.notificationRepository = notificationRepository;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
        this.events = events;
    }

    /**
     * Each notification with the names of its actor, novel and chapter, read in one batch per page. Without
     * {@code after}, the newest first by pages, as the bell scrolls. With {@code after}, only the notifications that
     * came, or grew, since the client last saw that seq, the oldest first: the client moves its cursor to the last seq
     * of the page and asks again, so that none is skipped however many came.
     */
    @Transactional(readOnly = true)
    Page<NotificationResponse> list(String email, boolean unreadOnly, long after, int page, int size) {
        Long userId = userDirectory.requireIdByEmail(email);
        Pageable pageable = PageRequest.of(Math.max(page, 0), Math.clamp(size, MIN_PAGE_SIZE, MAX_PAGE_SIZE));

        Page<NotificationEntity> notifications = after > 0
                ? notificationRepository.findForUserAfter(userId, after, unreadOnly, pageable)
                : notificationRepository.findForUser(userId, unreadOnly, pageable);
        PageLabels labels = labelsOf(notifications.getContent());

        return notifications.map(labels::describe);
    }

    /** @throws NotificationNotFoundException when the notification is not one of the user's */
    @Transactional(readOnly = true)
    NotificationResponse get(String email, Long notificationId) {
        Long userId = userDirectory.requireIdByEmail(email);
        NotificationEntity notification = notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId));

        return labelsOf(List.of(notification)).describe(notification);
    }

    /** A notification as its user sees it, for the push that announces it; empty once it is gone. */
    @Transactional(readOnly = true)
    public Optional<NotificationResponse> find(Long notificationId) {
        return notificationRepository.findById(notificationId)
                .map(notification -> labelsOf(List.of(notification)).describe(notification));
    }

    @Transactional(readOnly = true)
    long unreadCount(String email) {
        return notificationRepository.countByUserIdAndReadFalse(userDirectory.requireIdByEmail(email));
    }

    /** The badge of a user, for the stream of their bell. */
    @Transactional(readOnly = true)
    public long unreadCountOf(Long userId) {
        return notificationRepository.countByUserIdAndReadFalse(userId);
    }

    /** The highest seq of the notifications of a user, 0 when they have none: what a client up to date holds. */
    @Transactional(readOnly = true)
    public long latestSeqOf(Long userId) {
        return notificationRepository.findLatestSeq(userId);
    }

    /** @throws NotificationNotFoundException when the notification is not one of the user's */
    @Transactional
    void markRead(String email, Long notificationId) {
        Long userId = userDirectory.requireIdByEmail(email);
        notificationRepository.findByIdAndUserId(notificationId, userId)
                .orElseThrow(() -> new NotificationNotFoundException(notificationId))
                .markRead();

        events.publishEvent(new NotificationReadEvent(userId));
    }

    @Transactional
    void markAllRead(String email) {
        Long userId = userDirectory.requireIdByEmail(email);
        notificationRepository.markAllRead(userId);

        events.publishEvent(new NotificationReadEvent(userId));
    }

    private PageLabels labelsOf(List<NotificationEntity> notifications) {
        Set<Long> actorIds = idsOf(notifications, NotificationEntity::getActorId);
        Set<Long> novelIds = idsOf(notifications, NotificationEntity::getNovelId);
        Set<Long> chapterIds = idsOf(notifications, NotificationEntity::getChapterId);

        return new PageLabels(
                actorIds.isEmpty() ? Map.of() : userDirectory.cardsByIds(actorIds),
                novelIds.isEmpty() ? Map.of() : novelCatalog.novelsByIds(novelIds),
                chapterIds.isEmpty() ? Map.of() : chapterTitlesByIds(chapterIds));
    }

    private Map<Long, ChapterTitleProjection> chapterTitlesByIds(Collection<Long> chapterIds) {
        return notificationRepository.findChapterTitles(chapterIds).stream()
                .collect(Collectors.toMap(ChapterTitleProjection::getId, Function.identity()));
    }

    private static Set<Long> idsOf(List<NotificationEntity> notifications, Function<NotificationEntity, Long> id) {
        return notifications.stream().map(id).filter(Objects::nonNull).collect(Collectors.toSet());
    }

    /** What the notifications of a page name; an id of a deleted account, novel or chapter has no entry. */
    private record PageLabels(
            Map<Long, UserCardProjection> actors,
            Map<Long, NovelResponse> novels,
            Map<Long, ChapterTitleProjection> chapters) {

        NotificationResponse describe(NotificationEntity notification) {
            Optional<UserCardProjection> actor = find(actors, notification.getActorId());
            Optional<NovelResponse> novel = find(novels, notification.getNovelId());
            Optional<ChapterTitleProjection> chapter = find(chapters, notification.getChapterId());

            return new NotificationResponse(
                    notification.getId(),
                    notification.getSeq(),
                    notification.getType(),
                    actor.map(UserCardProjection::id).orElse(null),
                    actor.map(UserCardProjection::pseudo).orElse(null),
                    actor.map(UserCardProjection::avatarUrl).orElse(null),
                    novel.map(NovelResponse::id).orElse(null),
                    novel.map(NovelResponse::title).orElse(null),
                    novel.map(NovelResponse::coverImageUrl).orElse(null),
                    chapter.map(ChapterTitleProjection::getId).orElse(null),
                    chapter.map(ChapterTitleProjection::getChapterNumber).orElse(null),
                    chapter.map(ChapterTitleProjection::getTitle).orElse(null),
                    notification.getCommentKind(),
                    notification.getCommentId(),
                    notification.getBlockIndex(),
                    notification.getExcerpt(),
                    notification.getEventCount(),
                    notification.isRead(),
                    notification.getCreatedAt());
        }

        private static <T> Optional<T> find(Map<Long, T> labels, Long id) {
            return id == null ? Optional.empty() : Optional.ofNullable(labels.get(id));
        }
    }
}
