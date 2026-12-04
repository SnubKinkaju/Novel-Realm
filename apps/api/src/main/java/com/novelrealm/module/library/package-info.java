/** The library entries and categories of a reader. */
@ApplicationModule(
    displayName = "Library",
    allowedDependencies = {"module.account :: directory", "module.catalog :: novel", "platform.web"})
@NullMarked
package com.novelrealm.module.library;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
