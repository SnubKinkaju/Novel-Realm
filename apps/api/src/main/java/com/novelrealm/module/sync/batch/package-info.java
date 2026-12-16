/**
 * One round trip of the sync, {@code POST /api/sync}: the checks of a batch, the lock of the member's syncs, the apply
 * of each kind of entry in turn, and the answer.
 */
@NullMarked
package com.novelrealm.module.sync.batch;

import org.jspecify.annotations.NullMarked;
