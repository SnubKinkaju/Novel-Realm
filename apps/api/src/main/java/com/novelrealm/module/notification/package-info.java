/** The notification bell, fed by the events of the discussion. */
@ApplicationModule(
    displayName = "Notification",
    allowedDependencies = {
        "module.discussion :: message",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.notification;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
