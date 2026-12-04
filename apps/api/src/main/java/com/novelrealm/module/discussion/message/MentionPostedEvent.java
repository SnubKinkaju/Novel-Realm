package com.novelrealm.module.discussion.message;

/** A message that mentions a user: that user is told, in the transaction of the message. */
public record MentionPostedEvent(Long recipientId, MessagePostedEvent message) {}
