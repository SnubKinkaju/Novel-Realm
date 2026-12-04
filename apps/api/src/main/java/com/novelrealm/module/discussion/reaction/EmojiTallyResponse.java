package com.novelrealm.module.discussion.reaction;

/** An emoji and the number of readers who put it. */
public record EmojiTallyResponse(String emoji, long count) {}
