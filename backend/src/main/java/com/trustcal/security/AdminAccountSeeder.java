package com.trustcal.security;

import com.trustcal.entity.AdminUser;
import com.trustcal.repository.AdminUserRepository;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.beans.factory.annotation.Value;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.security.crypto.password.PasswordEncoder;
import org.springframework.stereotype.Component;
import org.springframework.transaction.annotation.Transactional;

/**
 * Makes sure the researcher accounts match the configuration at every start:
 * ADMIN_USERNAME / ADMIN_PASSWORD (role ADMIN) and, if VIEWER_PASSWORD is set, "viewer" (role VIEWER).
 * The environment is the source of truth: changing ADMIN_PASSWORD and restarting changes the password.
 */
@Component
public class AdminAccountSeeder implements ApplicationRunner {

    private static final Logger log = LoggerFactory.getLogger(AdminAccountSeeder.class);
    static final String VIEWER_USERNAME = "viewer";

    private final AdminUserRepository users;
    private final PasswordEncoder passwordEncoder;
    private final String adminUsername;
    private final String adminPassword;
    private final String viewerPassword;

    public AdminAccountSeeder(AdminUserRepository users, PasswordEncoder passwordEncoder,
                              @Value("${study.admin-username:admin}") String adminUsername,
                              @Value("${study.admin-password}") String adminPassword,
                              @Value("${study.viewer-password:}") String viewerPassword) {
        this.users = users;
        this.passwordEncoder = passwordEncoder;
        this.adminUsername = adminUsername;
        this.adminPassword = adminPassword;
        this.viewerPassword = viewerPassword;
    }

    @Override
    @Transactional
    public void run(ApplicationArguments args) {
        if ("admin123".equals(adminPassword)) {
            log.warn("ADMIN_PASSWORD is the local default 'admin123': set your own before deploying");
        }
        ensure(adminUsername, adminPassword, AdminUser.Role.ADMIN);
        if (viewerPassword != null && !viewerPassword.isBlank()) {
            ensure(VIEWER_USERNAME, viewerPassword, AdminUser.Role.VIEWER);
        }
    }

    private void ensure(String username, String password, AdminUser.Role role) {
        AdminUser user = users.findByUsername(username).orElse(null);
        if (user == null) {
            users.save(new AdminUser(username, passwordEncoder.encode(password), role));
            log.info("Created researcher account '{}' ({})", username, role);
            return;
        }
        boolean changed = false;
        if (!passwordEncoder.matches(password, user.getPasswordHash())) {
            user.setPasswordHash(passwordEncoder.encode(password));
            changed = true;
        }
        if (user.getRole() != role) {
            user.setRole(role);
            changed = true;
        }
        if (changed) {
            users.save(user);
            log.info("Updated researcher account '{}' from the configuration", username);
        }
    }
}
