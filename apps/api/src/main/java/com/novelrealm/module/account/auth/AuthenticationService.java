package com.novelrealm.module.account.auth;

import jakarta.servlet.http.HttpServletResponse;

import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Service;

import com.novelrealm.module.account.admin.AdminAccessService;
import com.novelrealm.module.account.user.AuthProviderType;
import com.novelrealm.module.account.user.UserEntity;
import com.novelrealm.module.account.user.UserRepository;
import com.novelrealm.module.account.user.UserResponse;
import com.novelrealm.platform.security.TokenService;

/** Signs a local account in: checks its credentials, then hands it the token of the API. */
@Service
class AuthenticationService {

    private final UserRepository userRepository;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokenService;
    private final AdminAccessService adminAccessService;

    AuthenticationService(
            UserRepository userRepository,
            PasswordEncoder passwordEncoder,
            TokenService tokenService,
            AdminAccessService adminAccessService) {
        this.userRepository = userRepository;
        this.passwordEncoder = passwordEncoder;
        this.tokenService = tokenService;
        this.adminAccessService = adminAccessService;
    }

    /**
     * @throws InvalidCredentialsException when the email is unknown, the password wrong, or the account a Google one
     */
    LoginResponse login(LoginRequest request, HttpServletResponse response) {
        String email = UserEntity.normalizeEmail(request.email());
        UserEntity user = userRepository.findByEmail(email).orElseThrow(InvalidCredentialsException::new);
        boolean passwordMatches = user.getProvider() != AuthProviderType.GOOGLE
                && passwordEncoder.matches(request.password(), user.getPassword());
        if (!passwordMatches) {
            throw new InvalidCredentialsException();
        }

        String token = tokenService.issue(user.getEmail(), response);

        return new LoginResponse(UserResponse.own(user, adminAccessService.isAdmin(user.getEmail())), token);
    }
}
