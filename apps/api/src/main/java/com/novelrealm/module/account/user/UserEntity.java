package com.novelrealm.module.account.user;

import java.time.Instant;
import java.util.Locale;
import java.util.Objects;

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

import org.hibernate.annotations.DynamicUpdate;
import org.jspecify.annotations.Nullable;

@Entity
@DynamicUpdate
@Table(name = "users")
public class UserEntity {

    @Id
    @GeneratedValue(strategy = GenerationType.IDENTITY)
    private @Nullable Long id;

    @Column(nullable = false)
    private String pseudo;

    @Column(nullable = false, unique = true)
    private String email;

    private @Nullable String password;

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

    private @Nullable String bio;

    // A local path under /uploads/avatars/, or the external URL of the Google picture.
    private @Nullable String avatarUrl;

    private @Nullable String bannerUrl;

    // An opaque JSON object of the clients, such as the accent colour and the reader settings.
    private @Nullable String preferences;

    @Column(length = 16)
    private @Nullable String language;

    // Whether the member is told of the new chapters of their library, which the app also checks in the background.
    @Column(nullable = false)
    private boolean autoLibraryUpdate;

    protected UserEntity() {}

    /** The times are those of the creation until {@link #onCreate()} sets those of the insert. */
    public UserEntity(String pseudo, String email, @Nullable String password, AuthProviderType provider) {
        Instant now = Instant.now();
        this.pseudo = pseudo;
        this.email = normalizeEmail(email);
        this.password = password;
        this.provider = provider;
        this.createdAt = now;
        this.updatedAt = now;
        this.sessionsValidFrom = now;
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

    /** The id the database gave the user: reading it before the user is saved is a bug. */
    public Long getId() {
        return Objects.requireNonNull(id, "The user is not saved yet");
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

    public @Nullable String getPassword() {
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

    public @Nullable String getBio() {
        return bio;
    }

    public void setBio(@Nullable String bio) {
        this.bio = bio;
    }

    public @Nullable String getAvatarUrl() {
        return avatarUrl;
    }

    public void setAvatarUrl(@Nullable String avatarUrl) {
        this.avatarUrl = avatarUrl;
    }

    public @Nullable String getBannerUrl() {
        return bannerUrl;
    }

    public void setBannerUrl(@Nullable String bannerUrl) {
        this.bannerUrl = bannerUrl;
    }

    public @Nullable String getLanguage() {
        return language;
    }

    public void setLanguage(@Nullable String language) {
        this.language = language;
    }

    public boolean isAutoLibraryUpdate() {
        return autoLibraryUpdate;
    }

    public void setAutoLibraryUpdate(boolean autoLibraryUpdate) {
        this.autoLibraryUpdate = autoLibraryUpdate;
    }

    public @Nullable String getPreferences() {
        return preferences;
    }

    public void setPreferences(@Nullable String preferences) {
        this.preferences = preferences;
    }
}
