package com.novelrealm.platform.security;

import java.time.Instant;
import java.util.Optional;

/**
 * The moment from which the tokens of a subject are accepted, which the account module knows and this library may not
 * read: a token issued before it was issued before a password change, or to an account deleted since and whose address
 * someone else took. Empty when no account holds the subject.
 */
public interface SessionValidityPort {

    Optional<Instant> sessionsValidFrom(String subject);
}
