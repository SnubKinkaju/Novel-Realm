/** The server-sent event streams: the open emitters by topic, their heartbeat and the threads that write to them. */
@ApplicationModule(displayName = "Stream", allowedDependencies = {})
@NullMarked
package com.novelrealm.platform.stream;

import org.jspecify.annotations.NullMarked;
import org.springframework.modulith.ApplicationModule;
