package com.novelrealm.module.account.user;

import java.util.List;

import org.springframework.http.ResponseEntity;
import org.springframework.security.core.Authentication;
import org.springframework.web.bind.annotation.GetMapping;
import org.springframework.web.bind.annotation.PathVariable;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RequestParam;
import org.springframework.web.bind.annotation.RestController;

@RestController
@RequestMapping("/api/users")
class UserController {

    private final UserService userService;

    UserController(UserService userService) {
        this.userService = userService;
    }

    @GetMapping
    ResponseEntity<List<UserResponse>> findAll(Authentication authentication) {
        return ResponseEntity.ok(userService.publicProfiles(authentication.getName()));
    }

    @GetMapping("/{id}")
    ResponseEntity<UserResponse> findById(@PathVariable Long id, Authentication authentication) {
        return ResponseEntity.ok(userService.publicProfile(authentication.getName(), id));
    }

    @GetMapping("/search")
    ResponseEntity<List<UserSearchResponse>> search(@RequestParam("q") String query, Authentication authentication) {
        return ResponseEntity.ok(userService.search(authentication.getName(), query));
    }
}
