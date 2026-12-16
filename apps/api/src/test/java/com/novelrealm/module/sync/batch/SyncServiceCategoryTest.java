package com.novelrealm.module.sync.batch;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.tuple;

import java.util.List;
import java.util.UUID;

import org.junit.jupiter.api.Test;

import com.novelrealm.module.sync.exchange.SyncRequest.SyncCategoryPush;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncMembership;
import com.novelrealm.module.sync.exchange.SyncRequest.SyncText;
import com.novelrealm.module.sync.exchange.SyncResponse;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncCategoryMerge;
import com.novelrealm.module.sync.exchange.SyncResponse.SyncCategoryPull;

/** The categories: a membership before its category, two of one name, a deletion. */
class SyncServiceCategoryTest extends SyncServiceFixtureTest {

    private static final UUID TO_READ = UUID.fromString("00000000-0000-4000-8000-000000000101");
    private static final UUID TO_READ_TOO = UUID.fromString("00000000-0000-4000-8000-000000000102");

    @Test
    void aMembershipThatArrivesBeforeItsCategoryWaitsForItsName() {
        Device phone = new Device(PHONE);

        SyncResponse first = phone.send(new Batch()
                .novel(withMemberships(novel("/saga"), new SyncMembership(TO_READ, true, 100))));
        SyncResponse named = phone.send(new Batch().category(named(TO_READ, "À lire", 90)));

        assertThat(first.categories()).singleElement().satisfies(category -> {
            assertThat(category.uuid()).isEqualTo(TO_READ);
            assertThat(category.name()).isNull();
        });

        assertThat(only(first.novels(), "/saga").categories()).containsExactly(new SyncMembership(TO_READ, true, 100));
        assertThat(named.categories()).singleElement()
                .satisfies(category -> assertThat(category.name()).isEqualTo(new SyncText("À lire", 90)));
    }

    @Test
    void twoCategoriesOfTheSameNameCreatedOfflineMergeIntoTheOlder() {
        new Device(PHONE).send(new Batch().category(named(TO_READ, "À lire", 100))
                .novel(withMemberships(novel("/first"), new SyncMembership(TO_READ, true, 100))));

        SyncResponse answer = new Device(TABLET).send(new Batch().category(named(TO_READ_TOO, "à lire", 110))
                .novel(withMemberships(novel("/second"), new SyncMembership(TO_READ_TOO, true, 110))));
        List<SyncResponse> phonePages = new Device(PHONE).pullAll();

        assertThat(answer.categoryMerges()).containsExactly(new SyncCategoryMerge(TO_READ_TOO, TO_READ));
        assertThat(answer.categories()).filteredOn(category -> category.uuid().equals(TO_READ_TOO)).singleElement()
                .satisfies(category -> assertThat(category.deletedAt()).isNotNull());
        assertThat(phonePages).flatExtracting(SyncResponse::novels)
                .filteredOn(novel -> novel.url().equals("/second"))
                .flatExtracting(novel -> novel.categories())
                .extracting(SyncMembership::uuid, SyncMembership::member)
                .contains(tuple(TO_READ, true));
    }

    @Test
    void aDeletedCategoryStaysDeletedAndTakesNoNewMembership() {
        Device phone = new Device(PHONE);
        phone.send(new Batch().category(named(TO_READ, "À lire", 100)));
        phone.send(new Batch().category(new SyncCategoryPush(TO_READ, null, null, null, 150L)));

        SyncResponse revived = new Device(TABLET).send(new Batch().category(named(TO_READ, "Lu", 200))
                .novel(withMemberships(novel("/saga"), new SyncMembership(TO_READ, true, 200))));

        SyncCategoryPull category = revived.categories().stream()
                .filter(pulled -> pulled.uuid().equals(TO_READ)).findFirst().orElseThrow();
        assertThat(category.deletedAt()).isEqualTo(150L);
        assertThat(only(revived.novels(), "/saga").categories()).isEmpty();
    }

    private static SyncCategoryPush named(UUID uuid, String name, long at) {
        return new SyncCategoryPush(uuid, new SyncText(name, at), null, null, null);
    }
}
