package com.novelrealm.module.messaging.composition;

import java.nio.charset.StandardCharsets;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;

import org.jspecify.annotations.Nullable;

import com.novelrealm.module.discussion.message.GifUrlValidator.GifAttachment;
import com.novelrealm.module.messaging.access.MessagingAccessService;

public record MessageContentValidator(MessageKind kind, @Nullable String text, @Nullable GifAttachment gif,
        @Nullable Long object, @Nullable Long reply, List<Long> mentions) {

    public static MessageContentValidator from(DirectMessageRequest request) {
        String text = request.text();
        String gif = request.gifUrl();
        boolean isText = request.kind() == MessageKind.TEXT;
        boolean isGif = request.kind() == MessageKind.GIF;
        var mentions = mentions(request.mentionedUserIds());

        if (isText != (text != null) || isGif != (gif != null) || (isText || isGif) == (request.objectId() != null)
                || (!isText && !mentions.isEmpty())) {
            throw MessagingAccessService.invalid("Le contenu ne correspond pas au type du message.");
        }

        return new MessageContentValidator(request.kind(), isText ? text(text) : null,
                isGif ? gifOf(request) : null,
                request.objectId(), request.replyToId(), mentions);
    }

    private static GifAttachment gifOf(DirectMessageRequest request) {
        return GifAttachment.attached(request.gifUrl(), request.gifPreviewUrl())
                .map(gif -> gif.describedAs(request.gifId(), request.gifWidth(), request.gifHeight()))
                .orElseThrow(() -> MessagingAccessService.invalid("Choisissez un GIF."));
    }

    public static String text(String raw) {
        String text = raw.strip();

        if (text.isEmpty() || raw.codePointCount(0, raw.length()) > 2000 || text.indexOf(0) >= 0) {
            throw MessagingAccessService.invalid("Écrivez entre 1 et 2 000 caractères.");
        }

        return text;
    }

    public static List<Long> mentions(@Nullable List<Long> ids) {
        return ids == null ? List.of() : ids.stream().distinct().sorted().toList();
    }

    public String fingerprint(long conversation) {
        try {
            var digest = MessageDigest.getInstance("SHA-256");

            // The GIF counts by its URL alone, as before its id and size were kept: a retry keeps its fingerprint.
            String gifUrl = gif == null ? null : gif.url();

            for (Object part : new Object[] {conversation, kind, text, gifUrl, object, reply, mentions}) {
                if (part != null) {
                    digest.update(part.toString().getBytes(StandardCharsets.UTF_8));
                }

                digest.update((byte) 0);
            }

            return HexFormat.of().formatHex(digest.digest());
        } catch (NoSuchAlgorithmException missing) {
            throw new IllegalStateException(missing);
        }
    }
}
