/** Chapter progress, chapter favorites, history and reading stats. */
@ApplicationModule(
    displayName = "Reading",
    allowedDependencies = {
        "module.library :: entry",
        "module.library :: migration",
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "module.catalog :: edition",
        "module.catalog :: merge",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.reading;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
