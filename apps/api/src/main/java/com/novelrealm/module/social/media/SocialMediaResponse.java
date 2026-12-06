package com.novelrealm.module.social.media;

/** An uploaded image, re-encoded by the server, waiting for the post that will carry it. */
public record SocialMediaResponse(long id, String url, int width, int height, int colour) {}
