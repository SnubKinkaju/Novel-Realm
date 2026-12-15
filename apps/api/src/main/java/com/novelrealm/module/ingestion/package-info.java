/** Fetching novels and chapters from their source. */
@ApplicationModule(
    displayName = "Ingestion",
    allowedDependencies = {
        "module.account :: admin",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "module.catalog :: edition",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.ingestion;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
