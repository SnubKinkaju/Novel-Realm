package com.novelrealm.module.sync.setting;

import java.util.Collection;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.exchange.SyncNovelId;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncHistoryClear;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;

/**
 * Applies the clears of the history a batch sends: the latest clear of each scope stays. A clear of the whole history
 * makes the older clears of one novel useless, and deletes them. A member holds at most {@value #MAX_CLEARS} clears:
 * a clear of a new novel past it is refused until a later batch.
 */
@Service
public class HistoryClearApplyService {

    static final int MAX_CLEARS = 10_000;

    private static final SyncNovelId EVERYTHING = new SyncNovelId("", "");

    private final HistoryClearRepository clears;

    HistoryClearApplyService(HistoryClearRepository clears) {
        this.clears = clears;
    }

    /**
     * Applies the clears pushed, whose scopes the validation of the batch checked.
     *
     * @param novels the novels of the batch, whose clears its chapters need
     * @return the clears that cover the novels of the batch after it, the ones it raised, and the ones refused
     */
    public AppliedClears apply(Scope scope, List<SyncHistoryClear> pushes, Collection<SyncNovelId> novels) {
        Set<SyncNovelId> wanted = new HashSet<>(novels);
        wanted.add(EVERYTHING);
        pushes.forEach(push -> wanted.add(keyOf(push.scope())));
        Map<SyncNovelId, HistoryClearProjection> held = new HashMap<>();
        clears.findOfScopes(scope.userId(), wanted).forEach(clear -> held.put(keyOf(clear), clear));
        Set<SyncNovelId> refused = overQuota(scope.userId(), pushes, held);
        Map<SyncNovelId, HistoryClearProjection> raised = new HashMap<>();

        for (SyncHistoryClear push : pushes) {
            SyncNovelId key = keyOf(push.scope());
            HistoryClearProjection before = held.get(key);

            if (!refused.contains(key) && (before == null || push.at() > before.at())) {
                HistoryClearProjection clear = new HistoryClearProjection(key.source(), key.url(), push.at(),
                        scope.nextSeq());
                held.put(key, clear);
                raised.put(key, clear);
            }
        }

        clears.upsert(scope.userId(), List.copyOf(raised.values()));

        if (raised.containsKey(EVERYTHING)) {
            clears.deleteCoveredBy(scope.userId(), raised.get(EVERYTHING).at());
        }

        return new AppliedClears(Map.copyOf(held), List.copyOf(raised.values()), refused);
    }

    /** The clears of novels new to the server past the member's quota, in the order of the batch. */
    private Set<SyncNovelId> overQuota(
            long userId, List<SyncHistoryClear> pushes, Map<SyncNovelId, HistoryClearProjection> held) {
        List<SyncNovelId> fresh = pushes.stream().map(push -> keyOf(push.scope()))
                .filter(key -> !held.containsKey(key) && !key.equals(EVERYTHING)).distinct().toList();

        if (fresh.isEmpty()) {
            return Set.of();
        }

        long room = Math.max(0, MAX_CLEARS - clears.countOfMember(userId));

        return fresh.stream().skip(room).collect(Collectors.toUnmodifiableSet());
    }

    /** The source and the address a scope names, both empty for the whole history. */
    public static SyncNovelId keyOf(String scope) {
        int separator = scope.indexOf(HistoryClearProjection.SCOPE_SEPARATOR);

        if (separator < 0) {
            return new SyncNovelId("", "");
        }

        return new SyncNovelId(scope.substring(0, separator), scope.substring(separator + 1));
    }

    private static SyncNovelId keyOf(HistoryClearProjection clear) {
        return new SyncNovelId(clear.source(), clear.address());
    }

    /**
     * The clears of a member's history once a batch applied.
     *
     * @param all     the clears that cover the novels of the batch, by the novel each covers, the whole history under
     *                empty keys
     * @param raised  the ones the batch created or moved later, which clear the readings already stored
     * @param refused the clears of novels refused for the quota
     */
    public record AppliedClears(
            Map<SyncNovelId, HistoryClearProjection> all, List<HistoryClearProjection> raised,
            Set<SyncNovelId> refused) {

        /** The stamp of the latest clear that covers a novel, 0 when none does. */
        public long clearedAt(SyncNovelId novel) {
            return Math.max(atOf(all.get(EVERYTHING)), atOf(all.get(novel)));
        }

        private static long atOf(@Nullable HistoryClearProjection clear) {
            return clear == null ? 0 : clear.at();
        }
    }
}
