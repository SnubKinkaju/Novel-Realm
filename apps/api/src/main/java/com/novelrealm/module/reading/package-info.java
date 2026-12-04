/** Chapter progress, chapter favorites, history and reading stats. */
@ApplicationModule(
    displayName = "Reading",
    allowedDependencies = {
        "module.library :: entry",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.reading;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
