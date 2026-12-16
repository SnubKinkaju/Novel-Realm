package com.novelrealm.module.sync.pull;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Objects;
import java.util.Optional;
import java.util.function.Function;

import org.springframework.context.MessageSource;
import org.springframework.context.i18n.LocaleContextHolder;
import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.category.MemberCategoryProjection;
import com.novelrealm.module.sync.exchange.SyncRequest;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncMembership;
import com.novelrealm.module.sync.exchange.SyncResponse;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncCategoryMerge;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncCategoryPull;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncChapterPull;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncNovelPull;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncRejection;
import com.novelrealm.module.sync.link.MergedWorkRepository;
import com.novelrealm.module.sync.link.MergedWorkRepository.MergeEntry;
import com.novelrealm.module.sync.novel.MemberNovelProjection;
import com.novelrealm.module.sync.pull.SyncPageService.Seqs;
import com.novelrealm.module.sync.pull.SyncPageService.SyncPage;
import com.novelrealm.module.sync.setting.HistoryClearProjection;
import com.novelrealm.module.sync.setting.MemberPreferenceProjection;
import com.novelrealm.module.sync.validation.SyncFindingsResponse;
import com.novelrealm.module.sync.validation.SyncFindingsResponse.Refusal;

/**
 * The answer of a batch: its echo, then the page past its cursor, each novel once as a document holding its
 * memberships and its chapters, each other row once, the echo's state first since it is the latest. The categories
 * merged into another carry the merge, so that every device moves its own.
 */
@Service
public class SyncAnswerService {

    static final int PAGE_MERGES = 1_000;

    private final SyncEchoService echoes;
    private final SyncPageService pages;
    private final MergedWorkRepository workMerges;
    private final MessageSource messages;

    SyncAnswerService(SyncEchoService echoes, SyncPageService pages, MergedWorkRepository workMerges,
            MessageSource messages) {
        this.echoes = echoes;
        this.pages = pages;
        this.workMerges = workMerges;
        this.messages = messages;
    }

    /** The cursor a batch pulls from, or nothing when the server cannot follow it. */
    public Optional<SyncCursorId> cursorOf(SyncRequest request, long lastSeq) {
        return SyncCursorId.parse(request.cursor(), lastSeq, workMerges.lastId());
    }

    /** The answer of a batch that must start over: the server applied nothing, and the device pulls from the start. */
    public SyncResponse reset(SyncRequest request, long lastSeq, long serverTime) {
        String start = SyncCursorId.start(lastSeq, workMerges.lastId()).text();

        return new SyncResponse(request.batchId(), serverTime, start, true, true, List.of(), List.of(), List.of(),
                List.of(), List.of(), List.of(), List.of(), List.of());
    }

    /**
     * The answer of a batch that applied, or applied already.
     *
     * @param batch the batch as it applied, after its checks
     */
    public SyncResponse answer(long userId, SyncRequest batch, SyncCursorId cursor, AnswerContext context) {
        PulledRowsProjection echo = echoes.echo(userId, batch);
        SyncPage page = pages.page(userId, cursor, context.seqs());
        PulledRowsProjection rows = echo.then(page.rows());
        List<MergeEntry> merges = workMerges.after(cursor.mergeId(), PAGE_MERGES);
        SyncCursorId next = merges.isEmpty() ? page.next() : page.next().withMerge(merges.getLast().id());
        List<SyncCategoryPull> categories = unique(rows.categories(), MemberCategoryProjection::uuid).stream()
                .map(MemberCategoryProjection::toPull).toList();

        return new SyncResponse(batch.batchId(), context.serverTime(), next.text(),
                page.more() || merges.size() == PAGE_MERGES, false, documentsOf(rows), categories,
                unique(rows.clears(), clear -> clear.toPull().scope()).stream().map(HistoryClearProjection::toPull)
                        .toList(),
                unique(rows.preferences(), MemberPreferenceProjection::key).stream()
                        .map(MemberPreferenceProjection::toPull).toList(),
                context.findings().clamped(), merges.stream().map(MergeEntry::merge).toList(),
                categoryMerges(rows.categories()), rejections(context.findings()));
    }

    private static List<SyncNovelPull> documentsOf(PulledRowsProjection rows) {
        Map<Long, List<SyncMembership>> memberships = new LinkedHashMap<>();
        unique(rows.memberships(), row -> List.of(row.novelRowId(), row.categoryUuid())).forEach(row -> memberships
                .computeIfAbsent(row.novelRowId(), novel -> new ArrayList<>()).add(row.toPull()));
        Map<Long, List<SyncChapterPull>> chapters = new LinkedHashMap<>();
        unique(rows.chapters(), row -> List.of(row.novelRowId(), row.url())).forEach(row -> chapters
                .computeIfAbsent(row.novelRowId(), novel -> new ArrayList<>()).add(row.toPull()));

        return unique(rows.novels(), MemberNovelProjection::id).stream()
                .map(novel -> new SyncNovelPull(novel.key().source(), novel.key().url(), novel.snapshot(),
                        novel.favorite(), novel.notes(), novel.chapterFlags(), novel.movedTo(), novel.customCover(),
                        memberships.getOrDefault(novel.id(), List.of()), chapters.getOrDefault(novel.id(), List.of()),
                        novel.link()))
                .toList();
    }

    private static List<SyncCategoryMerge> categoryMerges(List<MemberCategoryProjection> categories) {
        return unique(categories, MemberCategoryProjection::uuid).stream()
                .filter(category -> category.mergedInto() != null)
                .map(category -> new SyncCategoryMerge(category.uuid(), Objects.requireNonNull(category.mergedInto())))
                .toList();
    }

    private List<SyncRejection> rejections(SyncFindingsResponse findings) {
        return findings.refusals().stream().map(this::rejectionOf).toList();
    }

    private SyncRejection rejectionOf(Refusal refusal) {
        String message = messages.getMessage(refusal.reason().name(), null, refusal.reason().name(),
                LocaleContextHolder.getLocale());

        return new SyncRejection(refusal.entry().entity(), refusal.entry().source(), refusal.entry().url(),
                refusal.entry().chapterUrl(), refusal.entry().categoryUuid(), refusal.entry().preferenceKey(),
                refusal.reason(), Objects.requireNonNullElse(message, refusal.reason().name()), refusal.retryable());
    }

    /** The rows once each by their key, the first of each kept. */
    private static <T> List<T> unique(List<T> rows, Function<T, Object> key) {
        Map<Object, T> kept = new LinkedHashMap<>();
        rows.forEach(row -> kept.putIfAbsent(key.apply(row), row));

        return List.copyOf(kept.values());
    }

    /**
     * What the answer of a batch carries beside its rows.
     *
     * @param seqs       the last seq of the member's rows before and after the batch
     * @param serverTime the server's clock, in epoch milliseconds
     * @param findings   what the checks of the batch found
     */
    public record AnswerContext(Seqs seqs, long serverTime, SyncFindingsResponse findings) {}
}
