/** The activity of a reader: the chapter comments and passage comments they wrote, in one feed. */
@ApplicationModule(
    displayName = "Activity",
    allowedDependencies = {
        "module.discussion :: authored",
        "module.passage :: authored",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "module.catalog :: locator",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.activity;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
