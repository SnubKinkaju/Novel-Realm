package com.novelrealm.module.discussion.reaction;

/**
 * An emoji the reader reacts with, and how much: the sum of the reader's reactions with it, each one counting half as
 * much every two weeks. The app merges it with the ranking it keeps on the device.
 */
record FrequentReactionResponse(String emoji, double score) {}
