/** Chapter comments, reactions, votes, mentions, the rules of a message, and the GIF search proxy. */
@ApplicationModule(
    displayName = "Discussion",
    allowedDependencies = {
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "platform.web"
    })
@NullMarked
package com.novelrealm.module.discussion;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
