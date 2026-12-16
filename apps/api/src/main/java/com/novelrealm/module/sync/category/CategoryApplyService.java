package com.novelrealm.module.sync.category;

import java.util.ArrayList;
import java.util.Collection;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Locale;
import java.util.Map;
import java.util.Objects;
import java.util.Set;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.change.CategoryRetiredEvent;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncCategoryPush;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncNumber;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncGroup;
import com.novelrealm.module.sync.merge.SyncMergeService;
import com.novelrealm.module.sync.merge.SyncMergeService.RowMerge;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;

/**
 * Applies the categories of a batch: each field the latest change wins, a deletion is final whatever follows it, and
 * a category the batch's memberships name without the batch or the server holding it becomes a placeholder with an
 * empty name, which its own row fills when it arrives. A category deleted or merged into another is announced, so that
 * the shelves a member shares follow it. A member holds at most {@value #MAX_CATEGORIES} categories: a new one past it
 * is refused until a later batch, as the novels past their quota are.
 */
@Service
public class CategoryApplyService {

    /** The categories a member holds at most, the deleted ones included, since a deletion is kept for good. */
    static final int MAX_CATEGORIES = 1_000;

    /** The merges a membership follows at most, a category merged into one merged since into another. */
    static final int MAX_MERGE_HOPS = 16;

    private final MemberCategoryRepository categories;
    private final MembershipRepository memberships;
    private final SyncMergeService merge;
    private final ApplicationEventPublisher events;

    CategoryApplyService(MemberCategoryRepository categories, MembershipRepository memberships,
            SyncMergeService merge, ApplicationEventPublisher events) {
        this.categories = categories;
        this.memberships = memberships;
        this.merge = merge;
        this.events = events;
    }

    /**
     * Applies the categories pushed, a category sent twice in the order of the batch, and answers every category the
     * batch names as the server holds it now, by uuid, with those they were merged into, and the new ones refused for
     * the quota.
     *
     * @param namedByMemberships the categories the memberships of the batch name
     */
    public AppliedCategories apply(Scope scope, List<SyncCategoryPush> pushes, Set<UUID> namedByMemberships) {
        Set<UUID> named = new LinkedHashSet<>();
        pushes.forEach(push -> named.add(push.uuid()));
        named.addAll(namedByMemberships);
        Map<UUID, MemberCategoryProjection> stored = byUuid(categories.findByUuids(scope.userId(), named));
        Set<UUID> refused = overQuota(scope.userId(), named, stored);
        Map<UUID, MemberCategoryProjection> changed = new LinkedHashMap<>();

        for (SyncCategoryPush push : pushes) {
            if (!refused.contains(push.uuid())) {
                MemberCategoryProjection before = changed.getOrDefault(push.uuid(), stored.get(push.uuid()));
                MemberCategoryProjection merged = merged(scope, before, push);

                if (before == null || !merged.equals(before)) {
                    changed.put(push.uuid(), merged.changed(scope.nextSeq()));
                }

                if (before != null && before.id() != 0 && !before.deleted() && merged.deleted()) {
                    events.publishEvent(new CategoryRetiredEvent(scope.userId(), before.id(), null));
                }
            }
        }

        named.stream().filter(uuid -> !stored.containsKey(uuid) && !changed.containsKey(uuid))
                .filter(uuid -> !refused.contains(uuid))
                .forEach(uuid -> changed.put(uuid, MemberCategoryProjection.placeholder(uuid).changed(scope.nextSeq())));

        return new AppliedCategories(
                withMergeTargets(scope.userId(), written(scope, stored, List.copyOf(changed.values()))), refused);
    }

    /**
     * The category a membership naming {@code uuid} goes to: the one it was merged into, as the devices move theirs
     * once told of the merge, so that a membership sent before its device heard of it lands there too.
     */
    public static @Nullable MemberCategoryProjection followMerges(
            Map<UUID, MemberCategoryProjection> categories, UUID uuid) {
        MemberCategoryProjection category = categories.get(uuid);

        for (int hop = 0; hop < MAX_MERGE_HOPS && category != null && category.mergedInto() != null; hop++) {
            category = categories.get(category.mergedInto());
        }

        return category;
    }

    /**
     * Merges every live category whose name another live category of the member carries too, whatever its case, into
     * the oldest of them: its memberships move there, and it is deleted with the uuid it went into.
     */
    public void mergeSameNames(Scope scope, long serverNow) {
        Map<String, MemberCategoryProjection> kept = new HashMap<>();
        List<MemberCategoryProjection> absorbed = new ArrayList<>();

        for (MemberCategoryProjection category : categories.findLiveNamed(scope.userId())) {
            String name = category.name() == null ? "" : category.name().value().toLowerCase(Locale.ROOT);
            MemberCategoryProjection older = kept.putIfAbsent(name, category);

            if (older != null) {
                absorbed.add(category.absorbedInto(older, serverNow, scope.nextSeq()));
                scope.changedUnnamedRow();
                memberships.move(scope, category.id(), older.id());
                events.publishEvent(new CategoryRetiredEvent(scope.userId(), category.id(), older.id()));
            }
        }

        categories.upsert(scope.userId(), absorbed);
    }

    private MemberCategoryProjection merged(
            Scope scope, @Nullable MemberCategoryProjection before, SyncCategoryPush push) {
        MemberCategoryProjection base = before == null ? MemberCategoryProjection.placeholder(push.uuid()) : before;
        RowMerge row = merge.row(scope, base.authors());
        SyncText name = row.winner(SyncGroup.CATEGORY_NAME, base.name(), push.name(), SyncText::at);
        SyncNumber order = row.winner(SyncGroup.CATEGORY_ORDER, base.order(), push.order(), SyncNumber::at);
        SyncNumber flags = row.winner(SyncGroup.CATEGORY_FLAGS, base.flags(), push.flags(), SyncNumber::at);
        Long deletedAt = base.deleted() ? base.deletedAt() : push.deletedAt();

        return new MemberCategoryProjection(base.id(), base.uuid(), name, order, flags, deletedAt, base.mergedInto(),
                row.authors(), base.seq());
    }

    private Map<UUID, MemberCategoryProjection> written(
            Scope scope, Map<UUID, MemberCategoryProjection> stored, List<MemberCategoryProjection> changed) {
        Map<UUID, Long> ids = categories.upsert(scope.userId(), changed);
        Map<UUID, MemberCategoryProjection> named = new HashMap<>(stored);
        changed.forEach(category -> named.put(category.uuid(),
                category.storedAs(Objects.requireNonNull(ids.get(category.uuid())))));

        return named;
    }

    /** Whether a batch changes a name, which may make two categories share it. */
    public static boolean namesAny(Collection<SyncCategoryPush> pushes) {
        return pushes.stream().anyMatch(push -> push.name() != null);
    }

    /** Adds to {@code named} the categories its merged ones went into, as far as {@link #MAX_MERGE_HOPS}. */
    private Map<UUID, MemberCategoryProjection> withMergeTargets(
            long userId, Map<UUID, MemberCategoryProjection> named) {
        Map<UUID, MemberCategoryProjection> all = new HashMap<>(named);
        Set<UUID> missing = missingTargets(all);

        for (int hop = 0; hop < MAX_MERGE_HOPS && !missing.isEmpty(); hop++) {
            categories.findByUuids(userId, missing).forEach(category -> all.put(category.uuid(), category));
            missing = missingTargets(all);
        }

        return all;
    }

    private static Set<UUID> missingTargets(Map<UUID, MemberCategoryProjection> categories) {
        return categories.values().stream().map(MemberCategoryProjection::mergedInto).filter(Objects::nonNull)
                .filter(uuid -> !categories.containsKey(uuid)).collect(Collectors.toSet());
    }

    /** The categories new to the server past the member's quota, in the order the batch names them. */
    private Set<UUID> overQuota(long userId, Set<UUID> named, Map<UUID, MemberCategoryProjection> stored) {
        List<UUID> fresh = named.stream().filter(uuid -> !stored.containsKey(uuid)).toList();

        if (fresh.isEmpty()) {
            return Set.of();
        }

        long room = Math.max(0, MAX_CATEGORIES - categories.countOfMember(userId));

        return fresh.stream().skip(room).collect(Collectors.toUnmodifiableSet());
    }

    private static Map<UUID, MemberCategoryProjection> byUuid(List<MemberCategoryProjection> rows) {
        return rows.stream().collect(Collectors.toMap(MemberCategoryProjection::uuid, Function.identity()));
    }

    /**
     * The categories of a batch once applied.
     *
     * @param named   every category the batch names that the server holds, with those they were merged into, by uuid
     * @param refused the new categories refused for the quota, whose memberships were left out too
     */
    public record AppliedCategories(Map<UUID, MemberCategoryProjection> named, Set<UUID> refused) {}
}
