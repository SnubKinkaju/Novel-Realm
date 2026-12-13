package com.novelrealm.platform.storage;

import java.awt.image.BufferedImage;
import java.io.ByteArrayInputStream;
import java.io.IOException;

import javax.imageio.ImageIO;
import javax.imageio.ImageReader;
import javax.imageio.stream.ImageInputStream;

import com.novelrealm.platform.web.ApiException;
import com.novelrealm.platform.web.ErrorKind.Platform;

final class ImageUploadValidator {

    /** Dimensions are checked before the decoder allocates the pixels. */
    private static final long MAXIMUM_PIXELS = 50_000_000L;

    private ImageUploadValidator() {
    }

    static BufferedImage decode(byte[] upload) {
        try (ImageInputStream input = ImageIO.createImageInputStream(new ByteArrayInputStream(upload))) {
            var readers = input == null ? null : ImageIO.getImageReaders(input);

            if (readers == null || !readers.hasNext()) {
                throw new ApiException(Platform.IMAGE_UNREADABLE);
            }

            ImageReader reader = readers.next();

            try {
                reader.setInput(input, true, true);

                if ((long) reader.getWidth(0) * reader.getHeight(0) > MAXIMUM_PIXELS) {
                    throw new ApiException(Platform.IMAGE_TOO_LARGE);
                }

                return reader.read(0);
            } finally {
                reader.dispose();
            }
        } catch (IOException exception) {
            throw new ApiException(Platform.IMAGE_UNREADABLE);
        }
    }
}
