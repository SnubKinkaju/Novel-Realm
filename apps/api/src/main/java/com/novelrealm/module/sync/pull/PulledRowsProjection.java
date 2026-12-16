package com.novelrealm.module.sync.pull;

import java.util.List;
import java.util.stream.Stream;

import com.novelrealm.module.sync.category.MemberCategoryProjection;
import com.novelrealm.module.sync.category.MembershipProjection;
import com.novelrealm.module.sync.chapter.MemberChapterProjection;
import com.novelrealm.module.sync.novel.MemberNovelProjection;
import com.novelrealm.module.sync.setting.HistoryClearProjection;
import com.novelrealm.module.sync.setting.MemberPreferenceProjection;

/**
 * Member rows an answer carries. Every membership and chapter belongs to one of the novels, which the answer sends as
 * a document holding them.
 */
public record PulledRowsProjection(
        List<MemberNovelProjection> novels, List<MembershipProjection> memberships,
        List<MemberChapterProjection> chapters, List<MemberCategoryProjection> categories,
        List<HistoryClearProjection> clears, List<MemberPreferenceProjection> preferences) {

    static PulledRowsProjection empty() {
        return new PulledRowsProjection(List.of(), List.of(), List.of(), List.of(), List.of(), List.of());
    }

    /** These rows, then those of another answer. */
    PulledRowsProjection then(PulledRowsProjection other) {
        return new PulledRowsProjection(join(novels, other.novels), join(memberships, other.memberships),
                join(chapters, other.chapters), join(categories, other.categories), join(clears, other.clears),
                join(preferences, other.preferences));
    }

    /** The seq of a member row of any kind. */
    static long seqOf(Record row) {
        return switch (row) {
            case MemberNovelProjection novel -> novel.seq();
            case MemberChapterProjection chapter -> chapter.seq();
            case MembershipProjection membership -> membership.seq();
            case MemberCategoryProjection category -> category.seq();
            case HistoryClearProjection clear -> clear.seq();
            case MemberPreferenceProjection preference -> preference.seq();
            default -> throw new IllegalArgumentException(row.getClass().getName());
        };
    }

    private static <T> List<T> join(List<T> first, List<T> second) {
        return Stream.concat(first.stream(), second.stream()).toList();
    }
}
