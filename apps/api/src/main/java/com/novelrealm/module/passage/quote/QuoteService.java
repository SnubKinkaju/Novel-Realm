package com.novelrealm.module.passage.quote;

import java.util.Comparator;
import java.util.List;
import java.util.Objects;
import java.util.Optional;
import java.util.stream.IntStream;

import org.jspecify.annotations.Nullable;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService.BlockResolution;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.catalog.novel.NovelResponse;
import com.novelrealm.module.passage.annotation.InvalidPassageException;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.QuoteSpan;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;
import com.novelrealm.module.passage.quote.QuoteRepository.QuotedRange;
import com.novelrealm.module.passage.quote.QuoteResponse.QuotePlace;
import com.novelrealm.module.passage.quotecard.QuoteCardService;

/**
 * The quotes a reader keeps. The text is cut out of the chapter here from the coordinates the client sends, so that it
 * always matches the chapter, and frozen: the collection does not depend on the chapter, whose text is read again only
 * when the reader goes back to a quote.
 */
@Service
public class QuoteService {

    private static final String EMPTY_SELECTION = "La sélection est vide";

    private final QuoteRepository quoteRepository;
    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;
    private final UserDirectoryService userDirectory;
    private final QuoteCardService quoteCards;

    QuoteService(
            QuoteRepository quoteRepository,
            ChapterCatalogService chapterCatalog,
            NovelCatalogService novelCatalog,
            UserDirectoryService userDirectory,
            QuoteCardService quoteCards) {
        this.quoteRepository = quoteRepository;
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
        this.userDirectory = userDirectory;
        this.quoteCards = quoteCards;
    }

    /**
     * Keeps the quote, or returns the one the reader already kept over the same range: opening a card from a selection
     * saves its quote each time, and must not add a copy each time.
     *
     * @throws InvalidPassageException when the block is not in the chapter, or the selection empty or too long
     */
    @Transactional
    QuoteCreation create(String email, Long chapterId, CreateQuoteRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterResponse chapter = chapterCatalog.requireChapter(chapterId);
        List<String> blocks = ChapterCatalogService.splitBlocks(chapterCatalog.requireContent(chapterId));
        QuoteRange range = QuoteRange.from(blocks, request);
        Quotation quotation = range.capture(blocks);
        NovelResponse novel = novelCatalog.requireNovel(chapter.novelId());

        // Two saves of one selection at once would both find no quote and both insert: the second waits here.
        userDirectory.lockWriter(userId);
        Optional<PassageAnnotationEntity> kept = findSame(userId, chapterId, range.first(), quotation);

        if (kept.isPresent()) {
            PassageAnnotationEntity quote = kept.get();
            var card = quoteCards.cards(List.of(quote.getId())).get(quote.getId());
            var place = new QuotePlace(chapter, novel);

            return new QuoteCreation(QuoteResponse.from(quote, place, publication(userId, quote), card), false);
        }

        Anchor anchor = new Anchor(chapterId, range.first(), ChapterCatalogService.hashBlock(blocks.get(range.first())));
        PassageAnnotationEntity saved = quoteRepository.save(PassageAnnotationEntity.quote(userId, anchor, quotation));

        return new QuoteCreation(QuoteResponse.from(saved, chapter, novel), true);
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

    /** Where the quote stands in the current text of its chapter: the one read of a whole chapter text, on demand. */
    @Transactional(readOnly = true)
    QuoteAnchorResponse resolveAnchor(String email, Long quoteId) {
        return resolveAnchor(userDirectory.requireIdByEmail(email), quoteId);
    }

    /** The caller must authorize access to the publication before resolving its owner's private quote. */
    @Transactional(readOnly = true)
    public QuoteAnchorResponse resolveAnchor(long owner, long quoteId) {
        PassageAnnotationEntity quote = findOwn(owner, quoteId);
        ChapterResponse chapter = chapterCatalog.requireChapter(quote.getChapterId());
        List<String> blocks = ChapterCatalogService.splitBlocks(chapterCatalog.requireContent(quote.getChapterId()));

        BlockResolution resolution = resolve(blocks, quote);

        return new QuoteAnchorResponse(resolution.alive(), resolution.blockIndex(), chapter.id(), chapter.novelId());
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

    private record QuoteRange(int first, int start, int last, int end) {
        static QuoteRange from(List<String> blocks, CreateQuoteRequest request) {
            int first = request.blockIndex();
            int last = request.endBlockIndex() == null ? first : request.endBlockIndex();

            if (first < 0 || last < first || last >= blocks.size()) {
                throw new InvalidPassageException("Ce passage n'existe pas dans ce chapitre");
            }

            QuoteRange range = normalize(blocks, request, last);
            range.validateOffsets(blocks);

            return range;
        }

        private static QuoteRange normalize(List<String> blocks, CreateQuoteRequest request, int last) {
            int first = request.blockIndex();
            int start = Math.clamp(request.startOffset(), 0, blocks.get(first).length());
            int end = Math.clamp(request.endOffset(), 0, blocks.get(last).length());

            if (first < last && start == blocks.get(first).length()) {
                first++;
                start = 0;
            }

            if (first < last && end == 0) {
                last--;
                end = blocks.get(last).length();
            }

            return new QuoteRange(first, start, last, end);
        }

        private void validateOffsets(List<String> blocks) {
            if (first == last && end <= start) {
                throw new InvalidPassageException(EMPTY_SELECTION);
            }

            if (splitsCharacter(blocks.get(first), start) || splitsCharacter(blocks.get(last), end)) {
                throw new InvalidPassageException("La sélection coupe un caractère");
            }
        }

        Quotation capture(List<String> blocks) {
            StringBuilder excerpt = new StringBuilder();

            for (int index = first; index <= last; index++) {
                if (index > first) {
                    excerpt.append("\n\n");
                }

                excerpt.append(selectedPart(blocks.get(index), index));

                if (excerpt.length() > PassageAnnotationEntity.MAX_QUOTED_LENGTH) {
                    throw new InvalidPassageException(
                            "Une citation ne peut pas dépasser " + PassageAnnotationEntity.MAX_QUOTED_LENGTH + " caractères");
                }
            }

            if (excerpt.isEmpty()) {
                throw new InvalidPassageException(EMPTY_SELECTION);
            }

            QuoteSpan span = first == last ? null : new QuoteSpan(last, rangeHash(blockHashes(blocks.subList(first, last + 1))));

            return new Quotation(start, end, excerpt.toString(), span);
        }

        private String selectedPart(String block, int index) {
            String part = block.substring(index == first ? start : 0, index == last ? end : block.length());

            if (index == first) {
                part = part.stripLeading();
            }

            return index == last ? part.stripTrailing() : part;
        }

        private static boolean splitsCharacter(String text, int offset) {
            return offset > 0 && offset < text.length() && Character.isHighSurrogate(text.charAt(offset - 1))
                    && Character.isLowSurrogate(text.charAt(offset));
        }
    }

    private static BlockResolution resolve(List<String> blocks, PassageAnnotationEntity quote) {
        int first = quote.getBlockIndex();
        QuoteSpan span = quote.getQuoteSpan();

        if (span == null) {
            return ChapterCatalogService.resolveBlock(blocks, first, quote.getTextHash());
        }

        List<String> hashes = blockHashes(blocks);
        int width = span.endBlockIndex() - first + 1;

        return IntStream.rangeClosed(0, hashes.size() - width)
                .filter(index -> hashes.get(index).equals(quote.getTextHash()))
                .filter(index -> rangeHash(hashes.subList(index, index + width)).equals(span.hash()))
                .boxed()
                .min(Comparator.comparingLong(index -> Math.abs((long) index - first)))
                .map(index -> new BlockResolution(true, index))
                .orElseGet(BlockResolution::dead);
    }

    private static List<String> blockHashes(List<String> blocks) {
        return blocks.stream().map(ChapterCatalogService::hashBlock).toList();
    }

    private static String rangeHash(List<String> hashes) {
        return ChapterCatalogService.hashBlock(String.join("", hashes));
    }

    private PassageAnnotationEntity findOwn(long userId, Long quoteId) {
        return quoteRepository.findByIdAndUserIdAndKind(quoteId, userId, PassageAnnotationKind.QUOTE)
                .orElseThrow(() -> new QuoteNotFoundException(quoteId));
    }
}
