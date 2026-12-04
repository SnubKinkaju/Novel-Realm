package com.novelrealm.module.account.auth;

import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;

/** Creates the accounts: a local one with a hashed password, or a Google one on its first sign-in. */
@Service
class RegistrationService {

    private static final Logger log = LoggerFactory.getLogger(RegistrationService.class);

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final WelcomeMailService welcomeMailService;
    private final AdminAccessService adminAccessService;

    RegistrationService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            WelcomeMailService welcomeMailService,
            AdminAccessService adminAccessService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.welcomeMailService = welcomeMailService;
        this.adminAccessService = adminAccessService;
    }

    /** @throws EmailAlreadyUsedException when an account already signs in with this email */
    UserResponse register(RegisterRequest request) {
        if (userRepository.existsByEmail(request.email())) {
            throw new EmailAlreadyUsedException(request.email());
        }

        String hashedPassword = passwordEncoder.encode(request.password());
        UserEntity user = createAccount(
                new UserEntity(request.pseudo(), request.email(), hashedPassword, AuthProviderType.LOCAL));
        return UserResponse.own(user, adminAccessService.isAdmin(user.getEmail()));
    }

    /**
     * The account of this Google email, created on its first sign-in without a password, with the Google picture as
     * its avatar. An existing account of the same email, local or Google, is the one signed in.
     */
    UserEntity googleAccount(String email, String pseudo, String pictureUrl) {
        return userRepository.findByEmail(email).orElseGet(() -> {
            UserEntity user = new UserEntity(pseudo, email, null, AuthProviderType.GOOGLE);
            user.setAvatarUrl(pictureUrl);

            return createAccount(user);
        });
    }

    /** A welcome mail that fails does not fail the account. */
    private UserEntity createAccount(UserEntity user) {
        UserEntity saved = userRepository.save(user);

        try {
            welcomeMailService.send(saved.getEmail(), saved.getPseudo());
        } catch (RuntimeException exception) {
            log.warn("Failed to send the welcome email: {}", exception.getMessage());
        }

        return saved;
    }
}
