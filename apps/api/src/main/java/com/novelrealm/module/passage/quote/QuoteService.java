package com.novelrealm.module.passage.quote;

import java.util.List;
import java.util.Objects;
import java.util.Optional;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService.BlockResolution;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.passage.annotation.PassageAnchorService;
import com.novelrealm.module.passage.annotation.PassageAnchorService.ChapterAnchors;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.annotation.PassageErrorKind;
import com.novelrealm.module.passage.annotation.PassageHashValidator;
import com.novelrealm.module.passage.quote.QuoteRepository.QuotedRange;
import com.novelrealm.module.passage.quote.QuoteResponse.QuotePlace;
import com.novelrealm.module.passage.quote.QuoteSelectionValidator.QuoteRange;
import com.novelrealm.module.passage.quotecard.QuoteCardService;
import com.novelrealm.platform.web.ApiException;

/**
 * The quotes a reader keeps. The text is frozen when kept: the collection does not depend on the chapter, whose text is
 * read again only when the reader goes back to a quote. When the app selected in the text the server holds, the quote
 * is cut out of it from the coordinates the app sends, so that it always matches the chapter; an app that hashes its
 * blocks also sends the text of its selection, which is only logged when it differs. When the app read the chapter on
 * its site, which the server holds no text of or whose text moved or changed since, the quote keeps the text and the
 * hashes the app sent, compared with the server's text when there is one, and stands where it was kept.
 */
@Service
public class QuoteService {

    private final QuoteRepository quoteRepository;
    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;
    private final UserDirectoryService userDirectory;
    private final QuoteCardService quoteCards;
    private final PassageAnchorService anchorService;
    private final PassageHashValidator hashValidator;

    QuoteService(
            QuoteRepository quoteRepository,
            ChapterCatalogService chapterCatalog,
            NovelCatalogService novelCatalog,
            UserDirectoryService userDirectory,
            QuoteCardService quoteCards,
            PassageAnchorService anchorService,
            PassageHashValidator hashValidator) {
        this.quoteRepository = quoteRepository;
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
        this.userDirectory = userDirectory;
        this.quoteCards = quoteCards;
        this.anchorService = anchorService;
        this.hashValidator = hashValidator;
    }

    /**
     * Keeps the quote, or returns the one the reader already kept over the same range: opening a card from a selection
     * saves its quote each time, and must not add a copy each time.
     *
     * @throws ApiException when the block is not in the chapter, or the selection empty, too long or not quotable
     */
    @Transactional
    QuoteCreation create(String email, Long chapterId, CreateQuoteRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterResponse chapter = chapterCatalog.requireChapter(chapterId);
        ChapterAnchors anchors = anchorService.anchorsOf(chapterId);
        Selection selection = selectedInTheText(anchors, chapterId, request)
                ? cut(chapterId, anchors, request)
                : written(anchors, request);
        Quotation quotation = selection.quotation();
        NovelResponse novel = novelCatalog.requireNovel(chapter.novelId());

        // Two saves of one selection at once would both find no quote and both insert: the second waits here.
        userDirectory.lockWriter(userId);
        int firstBlock = selection.anchor().blockIndex();
        Optional<PassageAnnotationEntity> kept = findSame(userId, chapterId, firstBlock, quotation);

        if (kept.isPresent()) {
            PassageAnnotationEntity quote = kept.get();
            var card = quoteCards.cards(List.of(quote.getId())).get(quote.getId());
            var place = new QuotePlace(chapter, novel);

            return new QuoteCreation(QuoteResponse.from(quote, place, publication(userId, quote), card), false);
        }

        PassageAnnotationEntity saved =
                quoteRepository.save(PassageAnnotationEntity.quote(userId, selection.anchor(), quotation));

        return new QuoteCreation(QuoteResponse.from(saved, chapter, novel), true);
    }

    /**
     * Whether the app selected in the text the server holds: an older app, which sends no hash, always does, and one
     * that hashes its blocks when the server's text holds them as it hashed them.
     */
    private static boolean selectedInTheText(ChapterAnchors anchors, Long chapterId, CreateQuoteRequest request) {
        return anchors.hasText() && request.anchor().sentAnchor(chapterId)
                .map(first -> anchors.holdsRange(
                        first, request.lastBlockIndex(), request.endTextHash(), request.rangeHash()))
                .orElse(true);
    }

    /** The selection cut from the text of the chapter, a text the app sent that differs being logged. */
    private Selection cut(Long chapterId, ChapterAnchors anchors, CreateQuoteRequest request) {
        QuoteRange range = QuoteRange.from(anchors.blocks(), request);
        Quotation quotation = range.capture(anchors.blocks());

        QuoteSelectionValidator.requireQuotable(request.text());
        hashValidator.compareText(chapterId, request.blockIndex(), "quote", quotation.text(), request.text());

        return new Selection(anchors.requireAnchor(range.first()), quotation);
    }

    /** The selection as the app sent it, in a text the server does not hold, against which it is only compared. */
    private static Selection written(ChapterAnchors anchors, CreateQuoteRequest request) {
        Anchor first = anchors.anchorFor(request.anchor());
        Quotation quotation = QuoteSelectionValidator.sentQuotation(request);

        anchors.compareRangeWithText(first, request.lastBlockIndex(), request.endTextHash(), request.rangeHash());

        return new Selection(first, quotation);
    }

    private Optional<PassageAnnotationEntity> findSame(long userId, Long chapterId, int block, Quotation quotation) {
        QuotedRange range = new QuotedRange(userId, chapterId, block, quotation.startOffset(), quotation.endOffset());
        Integer lastBlock = endBlock(quotation.span());

        return quoteRepository.findSameRange(range).stream()
                .filter(quote -> Objects.equals(endBlock(quote.getQuoteSpan()), lastBlock))
                .findFirst();
    }

    private static @Nullable Integer endBlock(@Nullable QuoteSpan span) {
        return span == null ? null : span.endBlockIndex();
    }

    private @Nullable Long publication(long userId, PassageAnnotationEntity quote) {
        return quoteRepository.findPublications(userId, List.of(quote.getId())).stream()
                .map(QuoteRepository.PublishedQuoteProjection::getPostId)
                .findFirst()
                .orElse(null);
    }

    /**
     * Where the quote stands in the current text of its chapter, the one read of a whole chapter text, on demand; and
     * its anchor as stored, for an app that places it on its own blocks.
     */
    @Transactional(readOnly = true)
    QuoteAnchorResponse resolveAnchor(String email, Long quoteId) {
        return resolveAnchor(userDirectory.requireIdByEmail(email), quoteId);
    }

    /** The caller must authorize access to the publication before resolving its owner's private quote. */
    @Transactional(readOnly = true)
    public QuoteAnchorResponse resolveAnchor(long owner, long quoteId) {
        PassageAnnotationEntity quote = findOwn(owner, quoteId);
        ChapterResponse chapter = chapterCatalog.requireChapter(quote.getChapterId());
        int resolved = anchorService.anchorsOf(quote.getChapterId()).resolve(quote);
        BlockResolution resolution = resolved == ChapterAnchors.DEAD
                ? BlockResolution.dead()
                : new BlockResolution(true, resolved);

        return QuoteAnchorResponse.of(resolution, chapter, quote);
    }

    /** Marks one of the reader's quotes as a spoiler, or takes the mark back; the same call twice changes nothing. */
    @Transactional
    void markSpoiler(String email, Long quoteId, boolean spoiler) {
        findOwn(userDirectory.requireIdByEmail(email), quoteId).markSpoiler(spoiler);
    }

    /**
     * The quote goes with its card; the photo of the card is a file, deleted once the deletion commits. The reader is
     * locked before the card is read, as a photo save does, so that a save in progress commits first and the deletion
     * deletes the photo it stored.
     */
    @Transactional
    void delete(String email, Long quoteId) {
        long reader = userDirectory.requireIdByEmail(email);
        userDirectory.lockWriter(reader);
        PassageAnnotationEntity quote = findOwn(reader, quoteId);

        quoteCards.forget(quote.getId());
        quoteRepository.delete(quote);
    }

    /** The quote a reader asked to keep, and whether it was {@code created} now or kept already over the same range. */
    record QuoteCreation(QuoteResponse quote, boolean created) {
    }

    /** A selection ready to keep: the anchor of its first block and its text. */
    private record Selection(Anchor anchor, Quotation quotation) {
    }

    private PassageAnnotationEntity findOwn(long userId, Long quoteId) {
        return quoteRepository.findByIdAndUserIdAndKind(quoteId, userId, PassageAnnotationKind.QUOTE)
                .orElseThrow(() -> new ApiException(PassageErrorKind.QUOTE_NOT_FOUND));
    }
}
