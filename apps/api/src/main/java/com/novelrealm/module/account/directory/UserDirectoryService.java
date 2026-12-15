package com.novelrealm.module.account.directory;

import java.util.Collection;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.function.Function;
import java.util.stream.Collectors;

import org.jspecify.annotations.Nullable;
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

    /**
     * The id of the user who signs in with this email.
     *
     * @throws UserNotFoundException when no user signs in with this email
     */
    @Transactional(readOnly = true)
    public Long requireIdByEmail(String email) {
        return requireCardByEmail(email).id();
    }

    /**
     * The card of the user who signs in with this email.
     *
     * @throws UserNotFoundException when no user signs in with this email
     */
    @Transactional(readOnly = true)
    public UserCardProjection requireCardByEmail(String email) {
        return userRepository.findByEmail(email)
                .map(UserDirectoryService::toCard)
                .orElseThrow(() -> new UserNotFoundException(email));
    }

    /**
     * The card of the user of this id.
     *
     * @throws UserNotFoundException when the user does not exist
     */
    @Transactional(readOnly = true)
    public UserCardProjection requireCard(Long userId) {
        return userRepository.findById(userId)
                .map(UserDirectoryService::toCard)
                .orElseThrow(() -> new UserNotFoundException(userId));
    }

    /** Lock the reader because concurrent first writes have no progress row to lock. */
    @Transactional
    public void lockWriter(Long userId) {
        userRepository.lockWriter(userId);
    }

    /** The cards of the users that exist among these ids, by id: an unknown id has no entry. */
    @Transactional(readOnly = true)
    public Map<Long, UserCardProjection> cardsByIds(Collection<Long> userIds) {
        return userRepository.findAllById(userIds).stream()
                .map(UserDirectoryService::toCard)
                .collect(Collectors.toUnmodifiableMap(UserCardProjection::id, Function.identity()));
    }

    @Transactional(readOnly = true)
    public List<UserCardProjection> mentionCandidates(
            String query, List<Long> closestFirst, Long requesterId, int limit) {
        return userRepository.findMentionCandidates(query, closestFirst, requesterId, limit).stream()
                .map(UserDirectoryService::toCard)
                .toList();
    }

    @Transactional(readOnly = true)
    public Map<Long, UserCardProjection> mentionCards(Collection<Long> ids, @Nullable Long viewer, boolean writing) {
        if (ids.isEmpty()) {
            return Map.of();
        }

        return userRepository.visibleMentions(ids, viewer, writing).stream()
                .map(UserDirectoryService::toCard)
                .collect(Collectors.toUnmodifiableMap(UserCardProjection::id, Function.identity()));
    }

    /**
     * The members this reader does not see in the discussions.
     *
     * @param viewerId the signed-in reader, or null for an anonymous one, who hides nobody
     */
    @Transactional(readOnly = true)
    public HiddenMembersProjection hiddenFrom(@Nullable Long viewerId) {
        if (viewerId == null) {
            return HiddenMembersProjection.none();
        }

        return new HiddenMembersProjection(Set.copyOf(userRepository.hiddenFrom(viewerId)));
    }

    /**
     * The members among these who turned the automatic update of the library on, and so are told of new chapters, in
     * the order of their ids.
     */
    @Transactional(readOnly = true)
    public List<Long> autoLibraryUpdatersAmong(Collection<Long> userIds) {
        if (userIds.isEmpty()) {
            return List.of();
        }

        return userRepository.findAutoLibraryUpdaters(userIds.toArray(Long[]::new));
    }

    /** Whether one of the two members blocked the other. */
    @Transactional(readOnly = true)
    public boolean blocked(Long memberId, Long otherId) {
        return userRepository.blocked(memberId, otherId);
    }

    private static UserCardProjection toCard(UserEntity user) {
        return new UserCardProjection(user.getId(), user.getPseudo(), user.getAvatarUrl());
    }
}
