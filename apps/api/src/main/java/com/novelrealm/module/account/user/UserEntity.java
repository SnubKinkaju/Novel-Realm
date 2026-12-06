package com.novelrealm.module.account.user;

import java.time.Instant;
import java.util.Locale;

import jakarta.persistence.Column;
import jakarta.persistence.Entity;
import jakarta.persistence.EnumType;
import jakarta.persistence.Enumerated;
import jakarta.persistence.GeneratedValue;
import jakarta.persistence.GenerationType;
import jakarta.persistence.Id;
import jakarta.persistence.PrePersist;
import jakarta.persistence.PreUpdate;
import jakarta.persistence.Table;

@Entity
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private Long id;

    @Column(nullable = false)
    private String pseudo;

    @Column(nullable = false, unique = true)
    private String email;

    private String password;

    @Column(nullable = false, updatable = false)
    private Instant createdAt;

    @Column(nullable = false)
    private Instant updatedAt;

    // The tokens issued before this moment are refused (platform.security.SessionValidityPort).
    @Column(nullable = false)
    private Instant sessionsValidFrom;

    @Enumerated(EnumType.STRING)
    @Column(nullable = false)
    private AuthProviderType provider;

    private String bio;

    // A local path under /uploads/avatars/, or the external URL of the Google picture.
    private String avatarUrl;

    private String bannerUrl;

    // An opaque JSON object of the clients, such as the accent colour and the reader settings.
    private String preferences;

    protected UserEntity() {}

    public UserEntity(String pseudo, String email, String password, AuthProviderType provider) {
        this.pseudo = pseudo;
        this.email = normalizeEmail(email);
        this.password = password;
        this.provider = provider;
    }

    /**
     * The form an email is stored and compared in: one account per address, whatever case it is typed in. Accounts
     * created before this rule may hold another case, which is why {@link UserRepository} compares in lowercase.
     */
    public static String normalizeEmail(String email) {
        return email.strip().toLowerCase(Locale.ROOT);
    }

    @PrePersist
    void onCreate() {
        Instant now = Instant.now();
        this.createdAt = now;
        this.updatedAt = now;
        this.sessionsValidFrom = now;
    }

    @PreUpdate
    void onUpdate() {
        this.updatedAt = Instant.now();
    }

    public Long getId() {
        return id;
    }

    public String getPseudo() {
        return pseudo;
    }

    public void setPseudo(String pseudo) {
        this.pseudo = pseudo;
    }

    public String getEmail() {
        return email;
    }

    public String getPassword() {
        return password;
    }

    /** Signs every device out too: the tokens issued until now are refused from their next request on. */
    public void replacePassword(String password) {
        this.password = password;
        this.sessionsValidFrom = Instant.now();
    }

    public Instant getSessionsValidFrom() {
        return sessionsValidFrom;
    }

    public AuthProviderType getProvider() {
        return provider;
    }

    public Instant getCreatedAt() {
        return createdAt;
    }

    public String getBio() {
        return bio;
    }

    public void setBio(String bio) {
        this.bio = bio;
    }

    public String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public String getBannerUrl() {
        return bannerUrl;
    }

    public void setBannerUrl(String bannerUrl) {
        this.bannerUrl = bannerUrl;
    }

    public String getPreferences() {
        return preferences;
    }

    public void setPreferences(String preferences) {
        this.preferences = preferences;
    }
}
