package com.novelrealm.module.discussion.message;

/**
 * A message posted in reply: the author of the thread is told, and the author of the reply it answers, each by an event
 * of their own, in the transaction of the message.
 */
public record ReplyPostedEvent(Long recipientId, MessagePostedEvent message) {}
