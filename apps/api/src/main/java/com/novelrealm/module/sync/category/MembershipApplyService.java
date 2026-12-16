package com.novelrealm.module.sync.category;

import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.UUID;

import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncMembership;
import com.novelrealm.module.sync.merge.SyncMergeService;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;

/**
 * Applies the memberships of a batch: each pair of a novel and a category the latest change wins, a removal
 * included, a pair sent twice in the order of the batch. A membership in a category merged into another goes to that
 * one, as its device moves it once told of the merge, and its device pulls it since the batch did not name that
 * pair; one in a category deleted otherwise is left out, since the deletion is final.
 */
@Service
public class MembershipApplyService {

    private final MembershipRepository memberships;
    private final SyncMergeService merge;

    MembershipApplyService(MembershipRepository memberships, SyncMergeService merge) {
        this.memberships = memberships;
        this.merge = merge;
    }

    /**
     * Applies the memberships pushed to the live categories they name, each pair the latest change wins.
     *
     * @param pushes     the memberships pushed, by the row of their novel
     * @param categories the categories they name, as the server holds them, with those they were merged into, by uuid
     */
    public void apply(
            Scope scope, Map<Long, List<SyncMembership>> pushes, Map<UUID, MemberCategoryProjection> categories) {
        Map<Pair, MembershipProjection> stored = new HashMap<>();
        memberships.findOfNovels(pushes.keySet(), Long.MAX_VALUE)
                .forEach(row -> stored.put(new Pair(row.novelRowId(), row.categoryId()), row));
        Map<Pair, MembershipProjection> changed = new LinkedHashMap<>();

        pushes.forEach((novelRowId, novelPushes) -> novelPushes.forEach(push -> {
            MemberCategoryProjection category = CategoryApplyService.followMerges(categories, push.uuid());

            if (category != null && !category.deleted()) {
                Pair pair = new Pair(novelRowId, category.id());
                MembershipProjection before = changed.getOrDefault(pair, stored.get(pair));
                boolean won = merge.incomingWins(before == null ? null : before.toPull(), push,
                        SyncMembership::at, scope.tieWith(before == null ? null : before.changedBy()));

                if (won) {
                    changed.put(pair, new MembershipProjection(novelRowId, category.id(), category.uuid(),
                            push.member(), push.at(), scope.deviceId(), scope.nextSeq()));
                }

                if (won && !category.uuid().equals(push.uuid())) {
                    scope.changedUnnamedRow();
                }
            }
        }));

        memberships.upsert(scope.userId(), List.copyOf(changed.values()));
    }

    private record Pair(long novelRowId, long categoryId) {}
}
