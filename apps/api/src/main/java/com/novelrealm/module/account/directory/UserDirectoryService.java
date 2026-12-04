package com.novelrealm.module.account.directory;

import java.util.Collection;
import java.util.Map;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;

import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserNotFoundException;
import com.novelrealm.module.account.user.UserRepository;

/**
 * What the other modules know of the users. The signed-in principal of a request is an email: the other modules turn
 * it into an id here and keep only ids in their own tables.
 */
@Service
public class UserDirectoryService {

    private final UserRepository userRepository;

    UserDirectoryService(UserRepository userRepository) {
        this.userRepository = userRepository;
    }

    /** @throws UserNotFoundException when no user signs in with this email */
    @Transactional(readOnly = true)
    public Long requireIdByEmail(String email) {
        return requireCardByEmail(email).id();
    }

    /** @throws UserNotFoundException when no user signs in with this email */
    @Transactional(readOnly = true)
    public UserCardProjection requireCardByEmail(String email) {
        return userRepository.findByEmail(email)
                .map(UserDirectoryService::toCard)
                .orElseThrow(() -> new UserNotFoundException(email));
    }

    /** @throws UserNotFoundException when the user does not exist */
    @Transactional(readOnly = true)
    public UserCardProjection requireCard(Long userId) {
        return userRepository.findById(userId)
                .map(UserDirectoryService::toCard)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    /** The cards of the users that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, UserCardProjection> cardsByIds(Collection<Long> userIds) {
        return userRepository.findAllById(userIds).stream()
                .map(UserDirectoryService::toCard)
                .collect(Collectors.toUnmodifiableMap(UserCardProjection::id, Function.identity()));
    }

    private static UserCardProjection toCard(UserEntity user) {
        return new UserCardProjection(user.getId(), user.getPseudo(), user.getAvatarUrl());
    }
}
