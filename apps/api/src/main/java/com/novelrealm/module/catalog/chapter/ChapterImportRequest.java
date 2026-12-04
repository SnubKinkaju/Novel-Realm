package com.novelrealm.module.catalog.chapter;

import java.math.BigDecimal;

/**
 * A chapter as a source gives it.
 *
 * @param chapterNumber the number of the chapter in the catalogue
 * @param sourceNumber  its number at the source, which may have decimals
 */
public record ChapterImportRequest(Long novelId, int chapterNumber, BigDecimal sourceNumber, String title,
        String content) {
}
