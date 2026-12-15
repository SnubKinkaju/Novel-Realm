package com.novelrealm.module.account.directory;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;
import static org.mockito.ArgumentMatchers.any;
import static org.mockito.Mockito.mock;
import static org.mockito.Mockito.times;
import static org.mockito.Mockito.verify;
import static org.mockito.Mockito.when;

import java.util.List;
import java.util.Locale;
import java.util.Optional;

import org.junit.jupiter.api.Test;
import org.springframework.test.util.ReflectionTestUtils;

import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserNotFoundException;
import com.novelrealm.module.account.user.UserRepository;

class UserDirectoryServiceTest {

    private static final String EMAIL = "alice@example.com";
    private static final String AVATAR = "/uploads/avatars/a.png";

    private final UserRepository userRepository = mock(UserRepository.class);
    private final UserDirectoryService directory = new UserDirectoryService(userRepository);

    @Test
    void theCardOfAnEmailCarriesTheIdThePseudoAndTheAvatar() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.of(user(1L, "Alice")));

        assertThat(directory.requireCardByEmail(EMAIL)).isEqualTo(new UserCardProjection(1L, "Alice", AVATAR));
        assertThat(directory.requireIdByEmail(EMAIL)).isEqualTo(1L);
    }

    @Test
    void anUnknownEmailOrIdIsNotFound() {
        when(userRepository.findByEmail(EMAIL)).thenReturn(Optional.empty());
        when(userRepository.findById(9L)).thenReturn(Optional.empty());

        assertThatThrownBy(() -> directory.requireIdByEmail(EMAIL))
                .isInstanceOf(UserNotFoundException.class)
                .extracting(exception -> ((UserNotFoundException) exception).code().name())
                .isEqualTo("USER_NOT_FOUND");
        assertThatThrownBy(() -> directory.requireCard(9L))
                .isInstanceOf(UserNotFoundException.class)
                .extracting(exception -> ((UserNotFoundException) exception).code().name())
                .isEqualTo("USER_NOT_FOUND");
    }

    @Test
    void theCardsByIdsHoldOnlyTheUsersThatExist() {
        when(userRepository.findById(2L)).thenReturn(Optional.of(user(2L, "Bob")));
        when(userRepository.findAllById(List.of(1L, 2L, 9L))).thenReturn(List.of(user(1L, "Alice"), user(2L, "Bob")));

        assertThat(directory.requireCard(2L).pseudo()).isEqualTo("Bob");
        assertThat(directory.cardsByIds(List.of(1L, 2L, 9L)))
                .containsOnlyKeys(1L, 2L)
                .containsEntry(1L, new UserCardProjection(1L, "Alice", AVATAR));
    }

    @Test
    void theMentionCandidatesAreTheCardsOfTheUsersInTheOrderOfTheSearch() {
        when(userRepository.findMentionCandidates("al", List.of(2L), 1L, 8))
                .thenReturn(List.of(user(2L, "Alba"), user(3L, "Alpha")));

        assertThat(directory.mentionCandidates("al", List.of(2L), 1L, 8))
                .containsExactly(new UserCardProjection(2L, "Alba", AVATAR), new UserCardProjection(3L, "Alpha", AVATAR));
    }

    @Test
    void theAutoLibraryUpdatersOfNobodyAreNobodyWithoutAQuery() {
        when(userRepository.findAutoLibraryUpdaters(new Long[] {1L, 2L})).thenReturn(List.of(2L));

        assertThat(directory.autoLibraryUpdatersAmong(List.of(1L, 2L))).containsExactly(2L);
        assertThat(directory.autoLibraryUpdatersAmong(List.of())).isEmpty();
        verify(userRepository, times(1)).findAutoLibraryUpdaters(any());
    }

    private static UserEntity user(Long id, String pseudo) {
        UserEntity user = new UserEntity(pseudo, pseudo.toLowerCase(Locale.ROOT) + "@example.com", "hash", AuthProviderType.LOCAL);
        ReflectionTestUtils.setField(user, "id", id);
        user.setAvatarUrl(AVATAR);

        return user;
    }
}
