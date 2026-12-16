package com.novelrealm.module.sync.pull;

import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.category.MemberCategoryRepository;
import com.novelrealm.module.sync.category.MembershipRepository;
import com.novelrealm.module.sync.chapter.MemberChapterRepository;
import com.novelrealm.module.sync.chapter.MemberChapterRepository.ChapterKey;
import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.exchange.SyncRequest;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncNovelPush;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncPreference;
import com.novelrealm.module.sync.novel.MemberNovelProjection;
import com.novelrealm.module.sync.novel.MemberNovelRepository;
import com.novelrealm.module.sync.setting.HistoryClearApplyService;
import com.novelrealm.module.sync.setting.HistoryClearRepository;
import com.novelrealm.module.sync.setting.MemberPreferenceRepository;

/**
 * The echo of a batch: every entry it named, the categories its memberships name included, as the server holds it
 * once the batch applied, read back with one query per kind. The device takes it for the rows it has not changed
 * since, whatever their stamps, which is how a value that lost on the server, or a stamp the server lowered, reaches
 * the device that sent it.
 */
@Service
public class SyncEchoService {

    private final MemberNovelRepository novels;
    private final MemberChapterRepository chapters;
    private final MemberCategoryRepository categories;
    private final MembershipRepository memberships;
    private final HistoryClearRepository clears;
    private final MemberPreferenceRepository preferences;

    SyncEchoService(MemberNovelRepository novels, MemberChapterRepository chapters,
            MemberCategoryRepository categories, MembershipRepository memberships, HistoryClearRepository clears,
            MemberPreferenceRepository preferences) {
        this.novels = novels;
        this.chapters = chapters;
        this.categories = categories;
        this.memberships = memberships;
        this.clears = clears;
        this.preferences = preferences;
    }

    /** The entries of a batch, which the checks of the batch left in it, as the server holds them. */
    public PulledRowsProjection echo(long userId, SyncRequest batch) {
        Map<SyncNovelId, MemberNovelProjection> held = novels.findByKeys(userId, batch.novels().stream()
                .map(SyncEchoService::keyOf).distinct().toList()).stream()
                .collect(Collectors.toMap(MemberNovelProjection::key, Function.identity()));
        Set<ChapterKey> chapterKeys = new HashSet<>();
        Set<NamedMembership> named = new HashSet<>();

        for (SyncNovelPush novel : batch.novels()) {
            MemberNovelProjection row = held.get(keyOf(novel));

            if (row != null) {
                novel.chapters().forEach(chapter -> chapterKeys.add(new ChapterKey(row.id(), chapter.url())));
                novel.categories().forEach(membership -> named.add(new NamedMembership(row.id(), membership.uuid())));
            }
        }

        Set<UUID> categoryUuids = categoriesNamed(batch, named);
        Set<SyncNovelId> scopes = batch.historyClears().stream()
                .map(clear -> HistoryClearApplyService.keyOf(clear.scope())).collect(Collectors.toSet());

        return new PulledRowsProjection(List.copyOf(held.values()),
                memberships.findOfNovels(held.values().stream().map(MemberNovelProjection::id).toList(), Long.MAX_VALUE)
                        .stream().filter(row -> named.contains(new NamedMembership(row.novelRowId(),
                                row.categoryUuid()))).toList(),
                chapters.findByKeys(chapterKeys),
                categories.findByUuids(userId, categoryUuids),
                clears.findOfScopes(userId, scopes),
                preferences.findByKeys(userId, batch.preferences().stream().map(SyncPreference::key).toList(),
                        Long.MAX_VALUE));
    }

    private static Set<UUID> categoriesNamed(SyncRequest batch, Set<NamedMembership> memberships) {
        Set<UUID> uuids = new HashSet<>();
        batch.categories().forEach(category -> uuids.add(category.uuid()));
        memberships.forEach(membership -> uuids.add(membership.category()));

        return uuids;
    }

    private static SyncNovelId keyOf(SyncNovelPush novel) {
        return new SyncNovelId(novel.source(), novel.url());
    }

    private record NamedMembership(long novelRowId, UUID category) {}
}
