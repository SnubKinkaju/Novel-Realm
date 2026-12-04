package com.novelrealm.module.discussion.gif;

/** Whether this server has a GIF provider key: the app hides its GIF button rather than offer one that fails. */
record GifAvailabilityResponse(boolean available) {}
