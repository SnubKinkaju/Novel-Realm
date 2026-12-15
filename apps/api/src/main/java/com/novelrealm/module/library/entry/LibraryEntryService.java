package com.novelrealm.module.library.entry;

import java.util.Collection;
import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.category.CategoryService;

/**
 * The novels a reader follows. The reader is the signed-in email; every entry touched is one of theirs. The other
 * modules read the count of a reader's novels, the edition a reader follows a novel through, the editions of a
 * reader's library among some, and the readers an edition's new chapters concern.
 */
@Service
public class LibraryEntryService {

    private static final Set<ReadingStatus> AWAITING_CHAPTERS =
            EnumSet.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ);

    private final LibraryEntryRepository libraryEntryRepository;
    private final CategoryService categoryService;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final EditionService editions;
    private final LibraryMembershipService memberships;

    LibraryEntryService(
            LibraryEntryRepository libraryEntryRepository,
            CategoryService categoryService,
            UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog,
            EditionService editions,
            LibraryMembershipService memberships) {
        this.libraryEntryRepository = libraryEntryRepository;
        this.categoryService = categoryService;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
        this.editions = editions;
        this.memberships = memberships;
    }

    @Transactional(readOnly = true)
    List<LibraryEntryResponse> listForUser(String email) {
        Long userId = userDirectory.requireIdByEmail(email);
        List<LibraryEntryEntity> entries = libraryEntryRepository.findByUserIdOrderByAddedAtDesc(userId);

        Map<Long, NovelResponse> novels = novelCatalog.novelsByIds(
                entries.stream().map(LibraryEntryEntity::getNovelId).toList());
        return entries.stream()
                .map(entry -> toResponse(entry, Objects.requireNonNull(novels.get(entry.getNovelId()))))
                .toList();
    }

    /**
     * Idempotent: a novel in the library already answers its entry as it is, whatever status the request asks. A new
     * entry follows the novel through its first edition.
     */
    @Transactional
    EntryAddition add(String email, AddLibraryEntryRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        memberships.lock(userId);
        NovelResponse novel = novelCatalog.requireNovel(request.novelId());

        Optional<LibraryEntryEntity> existing = libraryEntryRepository.findByUserIdAndNovelId(userId, novel.id());

        if (existing.isPresent()) {
            return new EntryAddition(toResponse(existing.get(), novel), false);
        }

        memberships.clearLinks(userId, novel.id());
        ReadingStatus status = Objects.requireNonNullElse(request.status(), ReadingStatus.PLAN_TO_READ);
        Long chosen = request.editionId();
        Long editionId =
                chosen == null ? editions.defaultEditionOf(novel.id()) : editions.requireEditionOf(novel.id(), chosen);
        LibraryEntryEntity entry =
                libraryEntryRepository.save(new LibraryEntryEntity(userId, novel.id(), editionId, status));

        return new EntryAddition(toResponse(entry, novel), true);
    }

    @Transactional
    LibraryEntryResponse updateStatus(String email, Long novelId, ReadingStatus status) {
        long userId = userDirectory.requireIdByEmail(email);
        memberships.lock(userId);
        LibraryEntryEntity entry = requireOwnedEntry(userId, novelId);
        entry.setStatus(status);

        return toResponse(entry, novelCatalog.requireNovel(novelId));
    }

    @Transactional
    void remove(String email, Long novelId) {
        Long userId = userDirectory.requireIdByEmail(email);
        memberships.lock(userId);
        LibraryEntryEntity entry = requireOwnedEntry(userId, novelId);

        categoryService.removeNovelFromAllCategories(userId, novelId);
        libraryEntryRepository.delete(entry);
    }

    @Transactional(readOnly = true)
    public long countFollowedNovels(Long userId) {
        return libraryEntryRepository.countByUserId(userId);
    }

    /**
     * The readers who read a novel in this edition or plan to: those its new chapters concern, whether the ingestion
     * stored them or a member reported them, the readers of another edition of the work never. A paused or finished
     * novel is left.
     */
    @Transactional(readOnly = true)
    public List<Long> readerIdsAwaitingChapters(Long editionId) {
        return libraryEntryRepository.findUserIdsByEditionIdAndStatusIn(editionId, AWAITING_CHAPTERS);
    }

    /** The edition a reader follows a novel through, none when the novel is not in their library. */
    @Transactional(readOnly = true)
    public Optional<Long> editionOf(Long userId, Long novelId) {
        return libraryEntryRepository.findByUserIdAndNovelId(userId, novelId).map(LibraryEntryEntity::getEditionId);
    }

    /** The editions among these that the reader follows a novel of their library through; the others are left out. */
    @Transactional(readOnly = true)
    public List<Long> editionIdsInLibraryAmong(Long userId, Collection<Long> editionIds) {
        if (editionIds.isEmpty()) {
            return List.of();
        }

        return libraryEntryRepository.findEditionIdsOfUserAmong(userId, editionIds);
    }

    /** The entry of a novel, and whether it was {@code created} now or in the library already. */
    record EntryAddition(LibraryEntryResponse entry, boolean created) {
    }

    private LibraryEntryEntity requireOwnedEntry(Long userId, Long novelId) {
        return libraryEntryRepository.findByUserIdAndNovelId(userId, novelId)
                .orElseThrow(() -> new LibraryEntryNotFoundException(novelId));
    }

    private static LibraryEntryResponse toResponse(LibraryEntryEntity entry, NovelResponse novel) {
        return new LibraryEntryResponse(novel, entry.getStatus(), entry.getAddedAt());
    }
}
