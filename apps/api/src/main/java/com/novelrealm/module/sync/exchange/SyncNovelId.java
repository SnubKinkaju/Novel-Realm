package com.novelrealm.module.sync.exchange;

/**
 * The identity of a novel in the sync, the same on every device and on the server.
 *
 * @param source the family key of its source
 * @param url    its address at the source, relative to its site
 */
public record SyncNovelId(String source, String url) {}
