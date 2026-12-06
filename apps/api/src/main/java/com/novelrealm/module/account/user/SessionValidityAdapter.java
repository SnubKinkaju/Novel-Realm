package com.novelrealm.module.account.user;

import java.time.Instant;
import java.util.Optional;

import org.springframework.stereotype.Component;

import com.novelrealm.platform.security.SessionValidityPort;

/** The account of a token's subject, whatever case the subject carries, tells from when its tokens are accepted. */
@Component
class SessionValidityAdapter implements SessionValidityPort {

    private final UserRepository userRepository;

    SessionValidityAdapter(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Override
    public Optional<Instant> sessionsValidFrom(String subject) {
        return userRepository.findSessionsValidFromByEmail(subject);
    }
}
