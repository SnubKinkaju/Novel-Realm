package com.novelrealm.module.discussion.gif;

import java.util.List;

/**
 * A page of GIF.
 *
 * @param next the opaque cursor to send back for the next page, empty after the last one
 */
record GifPageResponse(
        List<GifResponse> results,
        String next
) {}
