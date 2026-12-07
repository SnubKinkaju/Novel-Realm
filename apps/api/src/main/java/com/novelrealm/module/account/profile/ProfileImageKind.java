package com.novelrealm.module.account.profile;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.account.user.UserEntity;

/** The two pictures of a profile: the directory of the uploads they are stored under, and how large they may be. */
enum ProfileImageKind {
    AVATAR("avatars", 2),
    BANNER("banners", 4);

    private final String directory;
    private final int maximumMegabytes;

    ProfileImageKind(String directory, int maximumMegabytes) {
        this.directory = directory;
        this.maximumMegabytes = maximumMegabytes;
    }

    String directory() {
        return directory;
    }

    int maximumMegabytes() {
        return maximumMegabytes;
    }

    @Nullable String urlOf(UserEntity user) {
        return switch (this) {
            case AVATAR -> user.getAvatarUrl();
            case BANNER -> user.getBannerUrl();
        };
    }

    void setUrl(UserEntity user, @Nullable String url) {
        switch (this) {
            case AVATAR -> user.setAvatarUrl(url);
            case BANNER -> user.setBannerUrl(url);
        }
    }
}
