package com.trustcal.security;

import com.trustcal.config.ApiException;
import com.trustcal.entity.AdminUser;
import com.trustcal.repository.AdminUserRepository;
import jakarta.servlet.http.HttpServletRequest;
import jakarta.validation.Valid;
import jakarta.validation.constraints.NotBlank;
import org.springframework.http.HttpStatus;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.web.bind.annotation.PostMapping;
import org.springframework.web.bind.annotation.RequestBody;
import org.springframework.web.bind.annotation.RequestMapping;
import org.springframework.web.bind.annotation.RestController;

import java.time.Instant;
import java.util.Optional;

/** Researcher sign-in: username and password in, signed JWT out. */
@RestController
@RequestMapping("/api/auth")
public class AuthController {

    public record LoginRequest(@NotBlank(message = "Please enter your username") String username,
                               @NotBlank(message = "Please enter your password") String password) {
    }

    public record LoginResponse(String token, Instant expiresAt, String username, String role) {
    }

    private final AdminUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final TokenService tokens;
    private final LoginRateLimiter rateLimiter;
    /** Compared against when the username does not exist, so both failures take the same time. */
    private final String dummyHash;

    public AuthController(AdminUserRepository users, PasswordEncoder passwordEncoder, TokenService tokens,
                          LoginRateLimiter rateLimiter) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.tokens = tokens;
        this.rateLimiter = rateLimiter;
        this.dummyHash = passwordEncoder.encode("not-a-real-password");
    }

    @PostMapping("/login")
    public LoginResponse login(@Valid @RequestBody LoginRequest request, HttpServletRequest http) {
        rateLimiter.check(http);   // 429 after 5 attempts per minute from one address
        Optional<AdminUser> user = users.findByUsername(request.username().trim());
        String hash = user.map(AdminUser::getPasswordHash).orElse(dummyHash);
        boolean passwordOk = passwordEncoder.matches(request.password(), hash);
        if (user.isEmpty() || !passwordOk) {
            // One message for both cases, so the response does not reveal which usernames exist
            throw new ApiException(HttpStatus.UNAUTHORIZED, "Incorrect username or password");
        }
        TokenService.IssuedToken token = tokens.issue(user.get());
        return new LoginResponse(token.value(), token.expiresAt(), user.get().getUsername(), user.get().getRole().name());
    }
}
