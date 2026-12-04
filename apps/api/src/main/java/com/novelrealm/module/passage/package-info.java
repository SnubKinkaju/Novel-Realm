/** Passage annotations: passage comments, passage reactions and quotes. */
@ApplicationModule(
    displayName = "Passage",
    allowedDependencies = {
        "module.discussion :: message",
        "module.discussion :: mention",
        "module.discussion :: reaction",
        "module.discussion :: vote",
        "module.discussion :: live",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.passage;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
