package com.novelrealm.module.discussion.message;

/**
 * A reader put an emoji, or a vote for, on the message of someone else: its author is told, in the transaction of the
 * gesture. Removing a reaction, and a vote against, publish nothing.
 *
 * @param reactorId the reader who reacted
 * @param message   the message reacted to, whose author is the one told
 */
public record ReactionPostedEvent(Long reactorId, MessagePostedEvent message) {}
