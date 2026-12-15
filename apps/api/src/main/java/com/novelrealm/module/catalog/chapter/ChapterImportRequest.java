package com.novelrealm.module.catalog.chapter;

import java.math.BigDecimal;

import org.jspecify.annotations.Nullable;

/**
 * A chapter as a source gives it.
 *
 * @param chapterNumber the number of the chapter in the catalogue
 * @param sourceNumber  its number at the source, which may have decimals
 * @param address       its address at the source, as the app's extension of the source names it, null when unknown
 */
public record ChapterImportRequest(Long novelId, int chapterNumber, BigDecimal sourceNumber, @Nullable String address,
        String title, String content) {
}
