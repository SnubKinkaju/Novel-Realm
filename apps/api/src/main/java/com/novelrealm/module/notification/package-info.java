/**
 * The notification bell, fed by the events of the discussion and the new chapters of the catalogue, whether the
 * ingestion stored them or a member reported them, the devices of the users, and the push that rings them.
 */
@ApplicationModule(
    displayName = "Notification",
    allowedDependencies = {
        "module.discussion :: message",
        "module.social :: follow",
        "module.messaging :: delivery",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "module.catalog :: sheet",
        "module.catalog :: merge",
        "module.library :: entry",
        "platform.web",
        "platform.stream"
    })
@NullMarked
package com.novelrealm.module.notification;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
