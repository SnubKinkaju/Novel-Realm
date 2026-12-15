package com.novelrealm.module.catalog.edition;

import java.time.Duration;
import java.time.Instant;
import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Propagation;
import org.springframework.transaction.annotation.Transactional;

/**
 * The editions of the works. A work holds the editions of the sources that publish it: the one stored with it, which a
 * member follows it through unless they chose another, then those that merges with other works brought in.
 */
@Service
public class EditionService {

    /** The source of the novels stored before the catalogue had a source. No member may report an edition of it. */
    public static final String LEGACY_SOURCE = "legacy";

    private static final Logger log = LoggerFactory.getLogger(EditionService.class);

    /** The first key of the advisory locks of the addresses that reports name, "SHET" in ASCII. */
    private static final int ADDRESS_LOCKS = 0x53484554;

    /**
     * How close the checks of two members must be for the members who follow an edition to trust them, as long as the
     * library of the app trusts a check.
     */
    private static final Duration CHECKS_PAIRED_WITHIN = Duration.ofHours(1);

    private final EditionRepository editionRepository;

    EditionService(EditionRepository editionRepository) {
        this.editionRepository = editionRepository;
    }

    /** The editions of a work, its own first, then those merges brought in; none for an unknown work. */
    @Transactional(readOnly = true)
    public List<EditionResponse> editionsOf(Long novelId) {
        return editionRepository.findAllOfWork(novelId).stream().map(EditionResponse::from).toList();
    }

    /** The editions of these ids, by id; an id no edition has is left out. */
    @Transactional(readOnly = true)
    public Map<Long, EditionResponse> editionsByIds(Collection<Long> editionIds) {
        return editionRepository.findAllById(editionIds).stream().map(EditionResponse::from)
                .collect(Collectors.toMap(EditionResponse::id, Function.identity()));
    }

    /**
     * The edition of this id.
     *
     * @throws EditionNotFoundException when the edition does not exist
     */
    @Transactional(readOnly = true)
    public EditionResponse requireEdition(Long editionId) {
        return editionRepository.findById(editionId).map(EditionResponse::from)
                .orElseThrow(EditionNotFoundException::new);
    }

    /**
     * The edition a member follows a work through when they name none: the one stored with the work, which stays its
     * default when a merge brings in others.
     *
     * @throws EditionNotFoundException when the work has no edition, as an unknown work has none
     */
    @Transactional(readOnly = true)
    public Long defaultEditionOf(Long novelId) {
        return editionRepository.findAllOfWork(novelId).stream().findFirst().map(EditionEntity::getId)
                .orElseThrow(EditionNotFoundException::new);
    }

    /** Moves every edition of the absorbed work to the kept work, as brought in by a merge now. */
    @Transactional
    public void moveEditions(Long absorbedNovelId, Long keptNovelId) {
        editionRepository.moveToWork(absorbedNovelId, keptNovelId, Instant.now());
    }

    /**
     * The edition a member names for a work.
     *
     * @throws EditionNotFoundException when the edition does not exist or is an edition of another work
     */
    @Transactional(readOnly = true)
    public Long requireEditionOf(Long novelId, Long editionId) {
        return editionRepository.findById(editionId).filter(edition -> edition.getNovelId().equals(novelId))
                .map(EditionEntity::getId)
                .orElseThrow(EditionNotFoundException::new);
    }

    /** The edition at this address of a source, which a report or the ingestion stored. */
    @Transactional(readOnly = true)
    public Optional<EditionResponse> findAt(String source, String address) {
        return editionRepository.findBySourceAndAddress(source, address).map(EditionResponse::from);
    }

    /** The editions known among these addresses of sources, with the rating and the readers of their work. */
    @Transactional(readOnly = true)
    public List<KnownEditionProjection> findKnown(Collection<SourcePage> pages) {
        if (pages.isEmpty()) {
            return List.of();
        }

        String[] sources = pages.stream().map(SourcePage::source).toArray(String[]::new);
        String[] addresses = pages.stream().map(SourcePage::address).toArray(String[]::new);

        return editionRepository.findKnown(sources, addresses).stream()
                .map(row -> new KnownEditionProjection(row.getSource(), row.getAddress(), row.getWork(),
                        row.getEdition(), row.getRating(), row.getRatings(), row.getReaders()))
                .toList();
    }

    /**
     * Makes the reports of one address of a source wait for each other until their transaction ends, the creation of
     * its edition included.
     */
    @Transactional(propagation = Propagation.MANDATORY)
    public void lockAddress(SourcePage page) {
        editionRepository.lockAddress(ADDRESS_LOCKS, page.source(), page.address());
    }

    /** The edition of a work created for the sheet a member reported first. */
    @Transactional
    public EditionResponse recordReported(Long novelId, SourceAddress at, Long memberId) {
        EditionEntity edition = new EditionEntity(novelId, at.source(), at.address(), at.language());
        edition.reportedBy(memberId, Instant.now());

        return EditionResponse.from(editionRepository.save(edition));
    }

    @Transactional(readOnly = true)
    public boolean isCreatedBy(Long editionId, Long memberId) {
        return requireEntity(editionId).isReportedBy(memberId);
    }

    /**
     * Whether a report of this member may write a change of the sheet fields of an edition, and records the write. The
     * member who created the edition may, and so may a second member who reports the change another one reported, once
     * the last write is {@code interval} old. Otherwise the change waits as that member's, so that one member alone
     * never rewrites what every member reads.
     *
     * @param change what the report would write, the same for two reports of the same fields
     */
    @Transactional
    public boolean agreeOnSheetChange(Long editionId, Long memberId, String change, Duration interval) {
        EditionEntity edition = requireEntity(editionId);
        Instant now = Instant.now();
        Instant last = edition.getLastReportedAt();
        boolean due = last == null || !last.plus(interval).isAfter(now);
        boolean creator = edition.isReportedBy(memberId);
        boolean seconded = edition.isProposedByAnother(change, memberId);

        if (due && (creator || seconded)) {
            edition.sheetRewritten(now);

            return true;
        }

        if (!creator && !seconded) {
            edition.propose(change, memberId);
        }

        return false;
    }

    /**
     * The edition of a work at a source.
     *
     * @throws EditionNotFoundException when the source publishes no edition of the work
     */
    @Transactional(readOnly = true)
    public EditionResponse requireEditionAt(Long novelId, String source) {
        return editionRepository.findFirstByNovelIdAndSourceOrderByIdAsc(novelId, source).map(EditionResponse::from)
                .orElseThrow(EditionNotFoundException::new);
    }

    /**
     * The edition of a work at a source, stored at this address the first time. A legacy work the source takes over
     * keeps its edition, and so its chapters, which moves to the source.
     */
    @Transactional
    public EditionResponse recordSourceEdition(Long novelId, SourceAddress at) {
        EditionEntity edition = editionRepository.findFirstByNovelIdAndSourceOrderByIdAsc(novelId, at.source())
                .or(() -> adoptedLegacyEdition(novelId, at))
                .orElseGet(() -> new EditionEntity(novelId, at.source(), at.address(), at.language()));

        return EditionResponse.from(editionRepository.save(edition));
    }

    /** Records what the source announced of the chapters of an edition. */
    @Transactional
    public void recordFreshness(Long editionId, SourceFreshnessProjection freshness) {
        requireEntity(editionId).setFreshness(freshness);
    }

    /**
     * Records what a report showed of the chapters of an edition, and that this member checked it at its source now.
     * The date of its latest chapter only moves forward: a report may carry no date, or only an older page of the list.
     * The members who follow the edition trust a check, and leave the source alone, only once two members checked it
     * within an hour of each other, from the earlier of the two checks: a member alone, who may have hidden what the
     * source lists, never holds them off it.
     */
    @Transactional
    public void recordReportedFreshness(Long editionId, SourceFreshnessProjection reported, Long memberId) {
        EditionEntity edition = requireEntity(editionId);
        Instant now = Instant.now();
        Instant known = edition.getFreshness().lastChapterAt();
        Instant latest = reported.lastChapterAt();

        if (latest == null || (known != null && known.isAfter(latest))) {
            latest = known;
        }

        edition.setFreshness(new SourceFreshnessProjection(reported.chapterCount(), reported.latestNumber(), latest));
        pairedCheck(edition, memberId, now).ifPresent(edition::setLastCheckedAt);
        edition.reportedCheck(memberId, now);
    }

    /** Records that the chapters of an edition were checked at its source now. */
    @Transactional
    public void markChecked(Long editionId) {
        requireEntity(editionId).setLastCheckedAt(Instant.now());
    }

    /**
     * The check the members may trust when this member checks the edition now: the previous check, when another member
     * reported it less than {@link #CHECKS_PAIRED_WITHIN} ago and it is later than the one they trust already.
     */
    private static Optional<Instant> pairedCheck(EditionEntity edition, Long memberId, Instant now) {
        Instant previous = edition.getReportedCheckAt();
        Long checker = edition.getReportedCheckBy();
        Instant trusted = edition.getLastCheckedAt();

        if (previous == null || checker == null || checker.equals(memberId)
                || previous.isBefore(now.minus(CHECKS_PAIRED_WITHIN))) {
            return Optional.empty();
        }

        return trusted != null && !previous.isAfter(trusted) ? Optional.empty() : Optional.of(previous);
    }

    private Optional<EditionEntity> adoptedLegacyEdition(Long novelId, SourceAddress at) {
        return editionRepository.findFirstByNovelIdAndSourceOrderByIdAsc(novelId, LEGACY_SOURCE)
                .map(legacy -> {
                    log.info("Legacy edition {} of novel {} taken over by the source {}.", legacy.getId(), novelId,
                            at.source());
                    legacy.relocate(at.source(), at.address(), at.language());

                    return legacy;
                });
    }

    private EditionEntity requireEntity(Long editionId) {
        return editionRepository.findById(editionId).orElseThrow(EditionNotFoundException::new);
    }

    /**
     * Where a source publishes a novel.
     *
     * @param source   the key of the source, such as {@code chikari}
     * @param address  the address of the novel at the source
     * @param language the language the source publishes it in
     */
    public record SourceAddress(String source, String address, String language) {

        public SourcePage page() {
            return new SourcePage(source, address);
        }
    }

    /**
     * The page of a novel at a source, which names an edition.
     *
     * @param source  the key of the source, such as {@code chikari}
     * @param address the address of the novel at the source
     */
    public record SourcePage(String source, String address) {}
}
