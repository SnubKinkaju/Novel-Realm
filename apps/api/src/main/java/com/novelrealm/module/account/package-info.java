/** Users, sign-in, profile and the admin allow-list. */
@ApplicationModule(
    displayName = "Account",
    allowedDependencies = {
        "platform.web",
        "platform.security",
        "platform.storage",
        "platform.mail"
    })
@NullMarked
package com.novelrealm.module.account;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
