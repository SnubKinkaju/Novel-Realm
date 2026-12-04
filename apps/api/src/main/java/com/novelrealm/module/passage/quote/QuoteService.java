package com.novelrealm.module.passage.quote;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.directory.UserDirectoryService;
import com.novelrealm.module.catalog.chapter.ChapterCatalogService;
import com.novelrealm.module.catalog.chapter.ChapterResponse;
import com.novelrealm.module.catalog.novel.NovelCatalogService;
import com.novelrealm.module.passage.annotation.InvalidPassageException;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Anchor;
import com.novelrealm.module.passage.annotation.PassageAnnotationEntity.Quotation;
import com.novelrealm.module.passage.annotation.PassageAnnotationKind;

/**
 * The quotes a reader keeps. The text is cut out of the chapter here from the coordinates the client sends, so that it
 * always matches the chapter, and frozen: the collection does not depend on the chapter, whose text is read again only
 * when the reader goes back to a quote.
 */
@Service
class QuoteService {

    private static final String EMPTY_SELECTION = "La sélection est vide";

    private final QuoteRepository quoteRepository;
    private final ChapterCatalogService chapterCatalog;
    private final NovelCatalogService novelCatalog;
    private final UserDirectoryService userDirectory;

    QuoteService(
            QuoteRepository quoteRepository,
            ChapterCatalogService chapterCatalog,
            NovelCatalogService novelCatalog,
            UserDirectoryService userDirectory) {
        this.quoteRepository = quoteRepository;
        this.chapterCatalog = chapterCatalog;
        this.novelCatalog = novelCatalog;
        this.userDirectory = userDirectory;
    }

    /** @throws InvalidPassageException when the block is not in the chapter, or the selection empty or too long */
    @Transactional
    QuoteResponse create(String email, Long chapterId, CreateQuoteRequest request) {
        Long userId = userDirectory.requireIdByEmail(email);
        ChapterResponse chapter = chapterCatalog.requireChapter(chapterId);
        String block = requireBlock(chapterCatalog.requireContent(chapterId), request.blockIndex());
        Quotation quotation = select(block, request.startOffset(), request.endOffset());

        Anchor anchor = new Anchor(chapterId, request.blockIndex(), ChapterCatalogService.hashBlock(block));
        PassageAnnotationEntity saved = quoteRepository.save(PassageAnnotationEntity.quote(userId, anchor, quotation));

        return QuoteResponse.from(saved, chapter, novelCatalog.requireNovel(chapter.novelId()));
    }

    /** Where the quote stands in the current text of its chapter: the one read of a whole chapter text, on demand. */
    @Transactional(readOnly = true)
    QuoteAnchorResponse resolveAnchor(String email, Long quoteId) {
        PassageAnnotationEntity quote = findOwn(email, quoteId);
        ChapterResponse chapter = chapterCatalog.requireChapter(quote.getChapterId());
        List<String> blocks = ChapterCatalogService.splitBlocks(chapterCatalog.requireContent(quote.getChapterId()));

        ChapterCatalogService.BlockResolution resolution =
                ChapterCatalogService.resolveBlock(blocks, quote.getBlockIndex(), quote.getTextHash());
        return new QuoteAnchorResponse(resolution.alive(), resolution.blockIndex(), chapter.id(), chapter.novelId());
    }

    @Transactional
    void delete(String email, Long quoteId) {
        quoteRepository.delete(findOwn(email, quoteId));
    }

    /** The block the app displays at this index; a mismatch means the app and the API split the chapter apart. */
    private static String requireBlock(String content, int blockIndex) {
        List<String> blocks = ChapterCatalogService.splitBlocks(content);

        if (blockIndex < 0 || blockIndex >= blocks.size()) {
            throw new InvalidPassageException("Ce passage n'existe pas dans ce chapitre");
        }

        return blocks.get(blockIndex);
    }

    /** The selection, its bounds clamped to the block: one character too far must not lose the reader's quote. */
    private static Quotation select(String block, int startOffset, int endOffset) {
        int start = Math.clamp(startOffset, 0, block.length());
        int end = Math.clamp(endOffset, 0, block.length());

        if (end <= start) {
            throw new InvalidPassageException(EMPTY_SELECTION);
        }

        String text = block.substring(start, end).strip();

        if (text.isEmpty()) {
            throw new InvalidPassageException(EMPTY_SELECTION);
        }

        if (text.length() > PassageAnnotationEntity.MAX_QUOTED_LENGTH) {
            throw new InvalidPassageException(
                    "Une citation ne peut pas dépasser " + PassageAnnotationEntity.MAX_QUOTED_LENGTH + " caractères");
        }

        return new Quotation(start, end, text);
    }

    private PassageAnnotationEntity findOwn(String email, Long quoteId) {
        Long userId = userDirectory.requireIdByEmail(email);

        return quoteRepository.findByIdAndUserIdAndKind(quoteId, userId, PassageAnnotationKind.QUOTE)
                .orElseThrow(() -> new QuoteNotFoundException(quoteId));
    }
}
