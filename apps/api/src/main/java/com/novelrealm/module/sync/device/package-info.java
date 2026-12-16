/**
 * The devices of a member and the batches they sent: the lock that serialises a member's syncs, the batches the
 * server remembers so that one sent again applies once, and the last one each device saw acknowledged, by which a
 * restored server tells a device to start over.
 */
@NullMarked
package com.novelrealm.module.sync.device;

import org.jspecify.annotations.NullMarked;
