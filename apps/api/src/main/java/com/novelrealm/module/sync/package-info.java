/**
 * The sync of a member's reading between their devices: each device keeps its own database and sends what changed
 * since its last batch, keyed by the source and the address of each novel and chapter, and pulls what the other
 * devices sent since its last page. The member's custom covers travel beside it, as images only their owner reads.
 */
@ApplicationModule(
    displayName = "Sync",
    allowedDependencies = {
        "module.account :: directory",
        "module.catalog :: extension",
        "module.catalog :: sheet",
        "platform.storage",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.sync;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
