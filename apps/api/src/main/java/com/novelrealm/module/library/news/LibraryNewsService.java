package com.novelrealm.module.library.news;

import java.time.Duration;
import java.time.Instant;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.edition.EditionChapterService;
import com.novelrealm.module.catalog.edition.EditionResponse;
import com.novelrealm.module.catalog.edition.EditionService;
import com.novelrealm.module.library.entry.LibraryEntryService;
import com.novelrealm.module.library.news.LibraryEditionRepository.Followed;
import com.novelrealm.module.library.news.LibraryNewsRequest.HeldEditionRequest;
import com.novelrealm.module.library.news.LibraryNewsResponse.EditionNewsResponse;

/**
 * The first step of an update of the library, before the app reads any source: the server answers the chapters it
 * holds that the app does not, and which editions a member checked at their source so recently that the app takes
 * those chapters as they are. The app reads the source of the others, then reports what it found.
 */
@Service
class LibraryNewsService {

    /**
     * How old a check of an edition at its source must be for the app to check it again. The answer carries it, so
     * that it changes without an update of the app.
     */
    static final Duration RECHECK_AFTER = Duration.ofHours(1);

    /** The new chapters answered per edition; past them, the app reads the whole list of the edition. */
    static final int MAX_NEW_CHAPTERS = 200;

    private final UserDirectoryService userDirectory;
    private final LibraryEntryService libraryEntries;
    private final EditionChapterService editionChapters;
    private final LibraryEditionRepository libraryEditions;
    private final EditionService editions;

    LibraryNewsService(
            UserDirectoryService userDirectory, LibraryEntryService libraryEntries,
            EditionChapterService editionChapters, LibraryEditionRepository libraryEditions, EditionService editions) {
        this.userDirectory = userDirectory;
        this.libraryEntries = libraryEntries;
        this.editionChapters = editionChapters;
        this.libraryEditions = libraryEditions;
        this.editions = editions;
    }

    /**
     * The novels of the member's library by title, each with the edition the member follows it through: the queue an
     * update of the library starts from, which then asks {@link #check} what is new for them.
     */
    @Transactional(readOnly = true)
    List<LibraryEditionResponse> editions(String email) {
        List<Followed> followed = libraryEditions.followedBy(userDirectory.requireIdByEmail(email));
        Map<Long, EditionResponse> byId = editions.editionsByIds(followed.stream().map(Followed::editionId).toList());

        return followed.stream()
                .<LibraryEditionResponse>mapMulti((novel, answer) -> {
                    EditionResponse edition = byId.get(novel.editionId());

                    if (edition != null) {
                        answer.accept(new LibraryEditionResponse(novel.novelId(), novel.title(), novel.status(),
                                novel.categoryIds(), novel.totalChapters(), novel.readChapters(),
                                novel.latestChapterNumber(), edition));
                    }
                })
                .toList();
    }

    /** What is new for the editions of the request that the member follows, in the order of the request. */
    @Transactional(readOnly = true)
    LibraryNewsResponse check(String email, LibraryNewsRequest request) {
        Long memberId = userDirectory.requireIdByEmail(email);
        Map<Long, Integer> heldUpTo = heldUpTo(request.editions());
        Set<Long> followed = Set.copyOf(libraryEntries.editionIdsInLibraryAmong(memberId, heldUpTo.keySet()));
        heldUpTo.keySet().retainAll(followed);

        Instant recentSince = Instant.now().minus(RECHECK_AFTER);
        List<EditionNewsResponse> editions = editionChapters.newsOf(memberId, heldUpTo, MAX_NEW_CHAPTERS).stream()
                .map(news -> EditionNewsResponse.from(news, recentSince))
                .toList();

        return new LibraryNewsResponse(RECHECK_AFTER.toSeconds(), editions);
    }

    /** The number each edition of the request holds up to, the first mention of an edition winning. */
    private static Map<Long, Integer> heldUpTo(List<HeldEditionRequest> editions) {
        Map<Long, Integer> heldUpTo = new LinkedHashMap<>();

        for (HeldEditionRequest edition : editions) {
            heldUpTo.putIfAbsent(edition.editionId(), edition.heldUpTo());
        }

        return heldUpTo;
    }
}
