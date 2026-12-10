package com.trustcal.security;

import com.trustcal.config.ApiException;
import io.github.resilience4j.ratelimiter.RateLimiter;
import io.github.resilience4j.ratelimiter.RateLimiterRegistry;
import jakarta.servlet.http.HttpServletRequest;
import org.springframework.http.HttpStatus;
import org.springframework.stereotype.Component;

/**
 * Limits sign-in attempts per client IP (Resilience4j rate limiter, config "login" in application.yml:
 * 5 attempts per minute), so a password cannot be guessed by trying thousands of times.
 */
@Component
public class LoginRateLimiter {

    private final RateLimiterRegistry registry;

    public LoginRateLimiter(RateLimiterRegistry registry) {
        this.registry = registry;
    }

    public void check(HttpServletRequest request) {
        RateLimiter limiter = registry.rateLimiter("login:" + clientIp(request), "login");
        if (!limiter.acquirePermission()) {
            throw new ApiException(HttpStatus.TOO_MANY_REQUESTS,
                    "Too many sign-in attempts. Please wait a minute and try again.");
        }
    }

    /**
     * Behind nginx every request comes from the nginx container, so nginx passes the real address in
     * X-Real-IP (it overwrites any value the browser sent). Without nginx (local development) the
     * header is absent and the direct address is used.
     */
    static String clientIp(HttpServletRequest request) {
        String forwarded = request.getHeader("X-Real-IP");
        return forwarded != null && !forwarded.isBlank() ? forwarded.trim() : request.getRemoteAddr();
    }
}
