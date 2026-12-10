package com.trustcal.entity;

import jakarta.persistence.*;

import java.time.Instant;

/** A researcher account for the dashboard. The password is stored only as a BCrypt hash. */
@Entity
@Table(name = "admin_user")
public class AdminUser {

    public enum Role {
        /** Everything: read, export, change settings, delete demo and simulated data. */
        ADMIN,
        /** Read and export only. */
        VIEWER
    }

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false, unique = true, length = 50)
    private String username;

    @Column(name = "password_hash", nullable = false, length = 100)
    private String passwordHash;

    @Enumerated(EnumType.STRING)
    @Column(name = "user_role", nullable = false, length = 20)   // not "role": a keyword in some SQL dialects
    private Role role;

    @Column(name = "created_at", nullable = false)
    private Instant createdAt = Instant.now();

    protected AdminUser() {
    }

    public AdminUser(String username, String passwordHash, Role role) {
        this.username = username;
        this.passwordHash = passwordHash;
        this.role = role;
    }

    public Long getId() { return id; }
    public String getUsername() { return username; }
    public String getPasswordHash() { return passwordHash; }
    public void setPasswordHash(String passwordHash) { this.passwordHash = passwordHash; }
    public Role getRole() { return role; }
    public void setRole(Role role) { this.role = role; }
    public Instant getCreatedAt() { return createdAt; }
}
