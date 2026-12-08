package com.novelrealm.module.social.member;

/** A member made their profile public: the follow requests waiting for them are accepted, as Instagram does. */
public record ProfileOpenedEvent(long memberId) {}
