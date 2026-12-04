package com.novelrealm.module.account.user;

import java.util.List;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

/** The users as anyone signed in may see them: their public profiles, and the suggestions of a mention. */
@Service
class UserService {

    private final UserRepository userRepository;

    UserService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    @Transactional(readOnly = true)
    List<UserResponse> publicProfiles() {
        return userRepository.findAll().stream().map(UserResponse::publicView).toList();
    }

    @Transactional(readOnly = true)
    UserResponse publicProfile(Long id) {
        return userRepository.findById(id)
                .map(UserResponse::publicView)
                .orElseThrow(() -> new UserNotFoundException(id));
    }

    /**
     * The users to suggest for a mention: at most eight whose pseudo contains the query, by pseudo, never the
     * requester, whom a mention of oneself would not serve.
     */
    @Transactional(readOnly = true)
    List<UserSearchResponse> search(String requesterEmail, String query) {
        String cleaned = query == null ? "" : query.strip();

        if (cleaned.isEmpty()) {
            return List.of();
        }

        Long requesterId = userRepository.findByEmail(requesterEmail)
                .orElseThrow(() -> new UserNotFoundException(requesterEmail))
                .getId();
        return userRepository.findTop8ByPseudoContainingIgnoreCaseOrderByPseudoAsc(cleaned).stream()
                .filter(user -> !user.getId().equals(requesterId))
                .map(UserSearchResponse::from)
                .toList();
    }
}
