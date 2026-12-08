package com.novelrealm.module.library.entry;

import java.util.EnumSet;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.library.membership.LibraryMembershipService;
import com.novelrealm.module.library.category.CategoryService;

/**
 * The novels a reader follows. The reader is the signed-in email; every entry touched is one of theirs. The other
 * modules read the count of a reader's novels, and the readers a novel's new chapters concern.
 */
@Service
public class LibraryEntryService {

    private static final Set<ReadingStatus> AWAITING_CHAPTERS =
            EnumSet.of(ReadingStatus.READING, ReadingStatus.PLAN_TO_READ);

    private final LibraryEntryRepository libraryEntryRepository;
    private final CategoryService categoryService;
    private final UserDirectoryService userDirectory;
    private final NovelCatalogService novelCatalog;
    private final LibraryMembershipService memberships;

    LibraryEntryService(
            LibraryEntryRepository libraryEntryRepository,
            CategoryService categoryService,
            UserDirectoryService userDirectory,
            NovelCatalogService novelCatalog,
            LibraryMembershipService memberships) {
        this.libraryEntryRepository = libraryEntryRepository;
        this.categoryService = categoryService;
        this.userDirectory = userDirectory;
        this.novelCatalog = novelCatalog;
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

    /** Idempotent: a novel in the library already answers its entry as it is, whatever status the request asks. */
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
        LibraryEntryEntity entry = libraryEntryRepository.save(new LibraryEntryEntity(userId, novel.id(), status));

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

    /** The readers who read a novel or plan to: those its new chapters concern. A paused or finished novel is left. */
    @Transactional(readOnly = true)
    public List<Long> readerIdsAwaitingChapters(Long novelId) {
        return libraryEntryRepository.findUserIdsByNovelIdAndStatusIn(novelId, AWAITING_CHAPTERS);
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
