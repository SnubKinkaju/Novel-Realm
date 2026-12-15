package com.novelrealm.module.account.profile;

import java.util.Map;

import org.jspecify.annotations.Nullable;
import org.springframework.context.ApplicationEventPublisher;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;
import org.springframework.transaction.annotation.Transactional;
import org.springframework.web.multipart.MultipartFile;
import tools.jackson.core.JacksonException;
import tools.jackson.databind.JsonNode;
import tools.jackson.databind.json.JsonMapper;
import tools.jackson.databind.node.JsonNodeFactory;
import tools.jackson.databind.node.ObjectNode;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.directory.AccountDeletedEvent;
import com.novelrealm.module.account.failure.AccountErrorKind;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserNotFoundException;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;
import com.novelrealm.platform.storage.FileStorageService;
import com.novelrealm.platform.web.ApiException;

/** The signed-in user's own account: the profile, the password, the pictures, and the deletion of the account. */
@Service
class ProfileService {

    static final int PSEUDO_MIN_LENGTH = 3;
    static final int PSEUDO_MAX_LENGTH = 30;
    static final int PREFERENCES_MAX_LENGTH = 20_000;


    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final FileStorageService fileStorageService;
    private final AdminAccessService adminAccessService;
    private final ApplicationEventPublisher events;
    private final AttemptThrottleService throttle;

    ProfileService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            FileStorageService fileStorageService,
            AdminAccessService adminAccessService,
            ApplicationEventPublisher events,
            AttemptThrottleService throttle) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.fileStorageService = fileStorageService;
        this.adminAccessService = adminAccessService;
        this.events = events;
        this.throttle = throttle;
    }

    @Transactional(readOnly = true)
    UserResponse ownProfile(String email) {
        return ownResponse(ownUser(email));
    }

    /**
     * Applies the fields the request carries and leaves the others; an empty bio clears the bio. The row is locked when
     * the preferences change, so that two devices saving at once both see their keys merged.
     */
    @Transactional
    UserResponse updateProfile(String email, UpdateProfileRequest request) {
        requireObjectOrNull(request.preferences());
        UserEntity user = request.preferences() == null ? ownUser(email) : lockedOwnUser(email);

        String language = request.validatedLanguage();

        if (language != null) {
            user.setLanguage(language);
        }

        if (request.autoLibraryUpdate() != null) {
            user.setAutoLibraryUpdate(request.autoLibraryUpdate());
        }

        if (request.pseudo() != null) {
            user.setPseudo(freePseudoOf(user, validPseudo(request.pseudo())));
        }

        if (request.bio() != null) {
            String bio = request.bio().strip();
            user.setBio(bio.isEmpty() ? null : bio);
        }

        if (request.preferences() != null) {
            user.setPreferences(storedPreferences(user.getPreferences(), request.preferences()));
        }

        return ownResponse(user);
    }

    /**
     * Replaces the password and signs every device out, the caller's included: {@link ProfileController} hands the
     * caller a new token.
     *
     * @throws PasswordChangeNotAllowedException when the account is a Google one, without a local password
     * @throws WrongCurrentPasswordException when the current password is wrong
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the current password was mistyped
     *     too often
     */
    @Transactional
    void changePassword(String email, ChangePasswordRequest request) {
        UserEntity user = ownUser(email);

        if (user.getProvider() == AuthProviderType.GOOGLE || user.getPassword() == null) {
            throw new PasswordChangeNotAllowedException();
        }

        throttle.requirePasswordCheckAllowed(user.getId());

        if (!passwordEncoder.matches(request.currentPassword(), user.getPassword())) {
            throw new WrongCurrentPasswordException();
        }

        throttle.passwordCheckSucceeded(user.getId());
        user.replacePassword(passwordEncoder.encode(request.newPassword()));
    }

    @Transactional
    UserResponse replaceImage(String email, ProfileImageKind kind, MultipartFile file) {
        UserEntity user = lockedOwnUser(email);
        String previous = kind.urlOf(user);
        kind.setUrl(user, fileStorageService.storeImage(file, user.getId(), kind.directory(), kind.maximumMegabytes()));

        if (previous != null) {
            fileStorageService.deleteAfterCommit(previous);
        }

        return ownResponse(user);
    }

    @Transactional
    UserResponse removeImage(String email, ProfileImageKind kind) {
        UserEntity user = lockedOwnUser(email);
        String previous = kind.urlOf(user);

        if (previous != null) {
            fileStorageService.deleteAfterCommit(previous);
        }

        kind.setUrl(user, null);

        return ownResponse(user);
    }

    /**
     * Deletes the account for good, with every file it uploaded: pictures, post images, quote-card photos. Everything
     * else that belongs to the user (library, shelves, progress, favorites, reviews, posts, quotes) goes with it through
     * the {@code ON DELETE CASCADE} foreign keys, which leave no row to find the files by: they go by their owner.
     */
    @Transactional
    void deleteAccount(String email) {
        UserEntity user = ownUser(email);
        userRepository.delete(user);
        fileStorageService.deleteAllOfOwnerAfterCommit(user.getId());

        events.publishEvent(new AccountDeletedEvent(user.getId()));
    }

    /**
     * Locks the row before loading it, so that a concurrent change of the same picture waits and then reads the path
     * the other committed, whose file it deletes in turn.
     */
    private UserEntity lockedOwnUser(String email) {
        userRepository.lockWriterByEmail(email);

        return ownUser(email);
    }

    private UserEntity ownUser(String email) {
        return userRepository.findByEmail(email).orElseThrow(() -> new UserNotFoundException(email));
    }

    private UserResponse ownResponse(UserEntity user) {
        return UserResponse.own(user, adminAccessService.isAdmin(user.getEmail()));
    }

    private static void requireObjectOrNull(@Nullable JsonNode preferences) {
        if (preferences != null && !preferences.isNull() && !preferences.isObject()) {
            throw new InvalidProfileFieldException(AccountErrorKind.PREFERENCES_NOT_AN_OBJECT);
        }
    }

    /**
     * The pseudo {@code pseudo}, unless another member goes by it, whatever its case. The member's own pseudo, or a
     * change of its case, stays free: accounts created before the check may share one, and each profile edit sends it.
     */
    private String freePseudoOf(UserEntity user, String pseudo) {
        boolean ownPseudo = pseudo.equalsIgnoreCase(user.getPseudo());

        if (!ownPseudo && userRepository.existsByPseudoIgnoreCaseAndIdNot(pseudo, user.getId())) {
            throw new ApiException(AccountErrorKind.PSEUDO_TAKEN);
        }

        return pseudo;
    }

    private static String validPseudo(String pseudo) {
        String cleaned = pseudo.strip();

        if (cleaned.length() < PSEUDO_MIN_LENGTH || cleaned.length() > PSEUDO_MAX_LENGTH) {
            throw new InvalidProfileFieldException(AccountErrorKind.PSEUDO_LENGTH,
                    Map.of("min", PSEUDO_MIN_LENGTH, "max", PSEUDO_MAX_LENGTH));
        }

        return cleaned;
    }

    /**
     * The stored preferences with the request merged in, as a JSON merge patch (RFC 7396) does: each client sends the
     * keys it knows, and the keys another client wrote stay. An explicit JSON {@code null} clears the preferences.
     */
    private static @Nullable String storedPreferences(@Nullable String stored, JsonNode preferences) {
        if (preferences.isNull()) {
            return null;
        }

        String serialized = mergePatch(parsed(stored), preferences).toString();

        if (serialized.length() > PREFERENCES_MAX_LENGTH) {
            throw new InvalidProfileFieldException(AccountErrorKind.PREFERENCES_TOO_LARGE);
        }

        return serialized;
    }

    /** An object merges key by key, recursively; a {@code null} removes its key; any other value replaces the target. */
    private static JsonNode mergePatch(@Nullable JsonNode target, JsonNode patch) {
        if (!patch.isObject()) {
            return patch;
        }

        ObjectNode merged = target instanceof ObjectNode object ? object.deepCopy() : JsonNodeFactory.instance.objectNode();

        for (Map.Entry<String, JsonNode> entry : patch.properties()) {
            if (entry.getValue().isNull()) {
                merged.remove(entry.getKey());
            } else {
                merged.set(entry.getKey(), mergePatch(merged.get(entry.getKey()), entry.getValue()));
            }
        }

        return merged;
    }

    /** Stored preferences that are not readable are replaced, as if there were none. */
    private static @Nullable JsonNode parsed(@Nullable String stored) {
        if (stored == null || stored.isBlank()) {
            return null;
        }

        try {
            return JsonMapper.shared().readTree(stored);
        } catch (JacksonException exception) {
            return null;
        }
    }
}
