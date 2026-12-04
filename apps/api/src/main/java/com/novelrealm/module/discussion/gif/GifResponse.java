package com.novelrealm.module.discussion.gif;

/**
 * A GIF of a search.
 *
 * @param url the animated GIF, small enough for a thread
 * @param previewUrl a still image of the same GIF, shown until the reader asks for the animation
 * @param width the width of the animated GIF, so that the layout does not jump while it loads
 * @param height its height, for the same reason
 */
record GifResponse(
        String id,
        String url,
        String previewUrl,
        int width,
        int height
) {}
