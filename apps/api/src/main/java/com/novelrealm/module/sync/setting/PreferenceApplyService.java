package com.novelrealm.module.sync.setting;

import java.util.ArrayList;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncPreference;
import com.novelrealm.module.sync.merge.SyncMergeService;
import com.novelrealm.module.sync.merge.SyncMergeService.Scope;

/** Applies the settings a batch sends: each key, the latest change wins. */
@Service
public class PreferenceApplyService {

    private final MemberPreferenceRepository preferences;
    private final SyncMergeService merge;

    PreferenceApplyService(MemberPreferenceRepository preferences, SyncMergeService merge) {
        this.preferences = preferences;
        this.merge = merge;
    }

    /** Applies the settings pushed, whose values the validation of the batch wrote as compact JSON. */
    public void apply(Scope scope, List<SyncPreference> pushes) {
        Map<String, SyncPreference> latest = pushes.stream().collect(Collectors.toMap(SyncPreference::key,
                Function.identity(), (first, second) -> second.at() >= first.at() ? second : first,
                LinkedHashMap::new));
        Map<String, MemberPreferenceProjection> stored = preferences
                .findByKeys(scope.userId(), latest.keySet(), Long.MAX_VALUE).stream()
                .collect(Collectors.toMap(MemberPreferenceProjection::key, Function.identity()));
        List<MemberPreferenceProjection> changed = new ArrayList<>();

        for (SyncPreference push : latest.values()) {
            MemberPreferenceProjection before = stored.get(push.key());
            boolean won = merge.incomingWins(before == null ? null : before.toPull(), push, SyncPreference::at,
                    scope.tieWith(before == null ? null : before.changedBy()));

            if (won) {
                changed.add(new MemberPreferenceProjection(push.key(), push.value(), push.at(), scope.deviceId(),
                        scope.nextSeq()));
            }
        }

        preferences.upsert(scope.userId(), changed);
    }
}
