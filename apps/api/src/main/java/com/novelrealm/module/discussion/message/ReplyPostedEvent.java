package com.novelrealm.module.discussion.message;

/** A message posted in reply to a thread: the author of the thread is told, in the transaction of the message. */
public record ReplyPostedEvent(Long recipientId, MessagePostedEvent message) {}
