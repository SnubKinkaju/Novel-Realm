package com.novelrealm.module.account.auth;

import java.util.Optional;

import jakarta.servlet.http.HttpServletRequest;
import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.throttle.AttemptThrottleService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;
import com.novelrealm.platform.security.TokenService;

/** Signs a local account in: checks its credentials, then hands it the token of the API. */
@Service
class AuthenticationService {

    private static final String UNKNOWN_ACCOUNT_PASSWORD = "the password of no account";

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AdminAccessService adminAccessService;
    private final AttemptThrottleService throttle;
    private final String unknownAccountHash;

    AuthenticationService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            AdminAccessService adminAccessService,
            AttemptThrottleService throttle) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.adminAccessService = adminAccessService;
        this.throttle = throttle;
        this.unknownAccountHash = passwordEncoder.encode(UNKNOWN_ACCOUNT_PASSWORD);
    }

    /**
     * @throws InvalidCredentialsException when the email is unknown, the password wrong, or the account a Google one
     * @throws com.novelrealm.module.account.throttle.TooManyAttemptsException when the client or the email made too
     *     many attempts
     */
    LoginResponse login(LoginRequest request, HttpServletRequest httpRequest, HttpServletResponse response) {
        String email = UserEntity.normalizeEmail(request.email());
        throttle.requireLoginAllowed(httpRequest, email);
        Optional<UserEntity> signedIn = authenticated(email, request.password());

        if (signedIn.isEmpty()) {
            throw new InvalidCredentialsException();
        }

        throttle.loginSucceeded(email);
        UserEntity user = signedIn.get();
        String token = tokenService.issue(user.getEmail(), response);

        return new LoginResponse(UserResponse.own(user, adminAccessService.isAdmin(user.getEmail())), token);
    }

    /**
     * The local account of this email if the password is its own. An unknown email or a Google account, which has no
     * password, is checked against a hash of its own, so that its refusal takes as long as a wrong password and the
     * timing does not tell which emails have an account.
     */
    private Optional<UserEntity> authenticated(String email, String password) {
        Optional<UserEntity> local = userRepository.findByEmail(email)
                .filter(user -> user.getProvider() != AuthProviderType.GOOGLE && user.getPassword() != null);
        String hash = local.map(UserEntity::getPassword).orElse(unknownAccountHash);
        boolean matches = passwordEncoder.matches(password, hash);

        return local.filter(user -> matches);
    }
}
