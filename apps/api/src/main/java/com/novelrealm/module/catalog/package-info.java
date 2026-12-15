/**
 * Novels, their editions and chapters, genres, chapter blocks, the sheets members report from the sources, and the
 * merges of works by the administrators.
 */
@ApplicationModule(
    displayName = "Catalog",
    allowedDependencies = {"module.account :: admin", "module.account :: directory", "module.account :: throttle",
        "platform.web"})
@NullMarked
package com.novelrealm.module.catalog;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
