/** Chapter comments, reactions, votes, mentions, the rules of a message, the GIF search proxy and favourite GIFs. */
@ApplicationModule(
    displayName = "Discussion",
    allowedDependencies = {
        "module.account :: directory",
        "module.catalog :: novel",
        "module.catalog :: chapter",
        "platform.web",
        "platform.stream"
    })
@NullMarked
package com.novelrealm.module.discussion;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
