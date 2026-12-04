package com.novelrealm.module.catalog.novel;

/**
 * A novel an import stored.
 *
 * @param created whether the catalogue had no novel of this source identity before
 */
public record NovelImportResponse(Long id, boolean created) {
}
