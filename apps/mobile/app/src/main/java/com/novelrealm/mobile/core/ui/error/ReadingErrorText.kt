package com.novelrealm.mobile.core.ui.error

import com.novelrealm.mobile.R

internal val catalogErrors = mapOf(
    "NOVEL_NOT_FOUND" to stringText(R.string.error_api_novel_not_found),
    "CHAPTER_NOT_FOUND" to stringText(R.string.error_api_chapter_not_found),
    "EDITION_NOT_FOUND" to stringText(R.string.error_api_edition_not_found),
    "GENRE_IDS_REQUIRED" to stringText(R.string.error_api_genre_ids_required),
    "SOURCE_UNKNOWN" to stringText(R.string.error_api_source_unknown),
    "ADDRESS_NOT_ON_SOURCE" to stringText(R.string.error_api_address_not_on_source),
    "SOURCE_LANGUAGE_MISMATCH" to stringText(R.string.error_api_source_language_mismatch),
    "EDITION_FULL" to stringText(R.string.error_api_edition_full),
)

internal val libraryErrors = mapOf(
    "SHELF_NOT_FOUND" to stringText(R.string.error_api_shelf_not_found),
    "SHELF_NAME_TAKEN" to stringText(R.string.error_api_shelf_name_taken, "name"),
    "SHELF_NAME_REQUIRED" to stringText(R.string.error_api_shelf_name_required),
    "SHELF_NAME_TOO_LONG" to pluralText(R.plurals.error_api_shelf_name_too_long, "max"),
    "SHELF_OR_NOVEL_NOT_FOUND" to stringText(R.string.error_api_shelf_or_novel_not_found),
    "LIBRARY_ENTRY_EXISTS" to stringText(R.string.error_api_library_entry_exists),
    "LIBRARY_ENTRY_NOT_FOUND" to stringText(R.string.error_api_library_entry_not_found),
    "CHAPTER_MAP_MISMATCH" to stringText(R.string.error_api_chapter_map_mismatch),
    "STATUS_REQUIRED" to stringText(R.string.error_api_status_required),
)

internal val readingErrors = mapOf(
    "FAVORITE_EXISTS" to stringText(R.string.error_api_favorite_exists),
    "FAVORITE_NOT_FOUND" to stringText(R.string.error_api_favorite_not_found),
    "DUPLICATE_SELECTION" to stringText(R.string.error_api_duplicate_selection),
    "FOLLOWED_NOVEL_NOT_FOUND" to stringText(R.string.error_api_followed_novel_not_found),
    "RESUME_LIMIT_INVALID" to stringText(R.string.error_api_resume_limit_invalid),
    "CONFLICTING_CHAPTER_STATES" to stringText(R.string.error_api_conflicting_chapter_states),
    "CHAPTER_OUTSIDE_NOVEL" to stringText(R.string.error_api_chapter_outside_novel),
    "PERCENT_OUT_OF_RANGE" to stringText(R.string.error_api_percent_out_of_range, "min", "max"),
)

internal val passageErrors = mapOf(
    "ANNOTATION_NOT_FOUND" to stringText(R.string.error_api_annotation_not_found),
    "PASSAGE_NOT_IN_CHAPTER" to stringText(R.string.error_api_passage_not_in_chapter),
    "SELECTION_EMPTY" to stringText(R.string.error_api_selection_empty),
    "SELECTION_SPLITS_CHARACTER" to stringText(R.string.error_api_selection_splits_character),
    "QUOTE_TOO_LONG" to pluralText(R.plurals.error_api_quote_too_long, "max"),
    "QUOTE_NOT_FOUND" to stringText(R.string.error_api_quote_not_found),
    "BLOCK_REQUIRED" to stringText(R.string.error_api_block_required),
    "BLOCK_INDEX_INVALID" to stringText(R.string.error_api_block_index_invalid),
    "ANCHOR_INVALID" to stringText(R.string.error_api_anchor_invalid),
    "PASSAGE_HASH_MISMATCH" to stringText(R.string.error_api_passage_hash_mismatch),
    "EXCERPT_TOO_LONG" to pluralText(R.plurals.error_api_excerpt_too_long, "max"),
    "QUOTE_TEXT_INVALID" to stringText(R.string.error_api_quote_text_invalid),
    "ANNOTATION_SPOILER_HIDDEN" to stringText(R.string.error_api_annotation_spoiler_hidden),
    "SELECTION_START_REQUIRED" to stringText(R.string.error_api_selection_start_required),
    "SELECTION_START_INVALID" to stringText(R.string.error_api_selection_start_invalid),
    "SELECTION_END_REQUIRED" to stringText(R.string.error_api_selection_end_required),
    "SELECTION_END_INVALID" to stringText(R.string.error_api_selection_end_invalid),
    "QUOTE_CARD_UNKNOWN_SCHEMA" to stringText(R.string.error_api_quote_card_unknown_schema),
    "QUOTE_CARD_UNKNOWN_LOOK" to stringText(R.string.error_api_quote_card_unknown_look),
    "QUOTE_CARD_UNKNOWN_RATIO" to stringText(R.string.error_api_quote_card_unknown_ratio),
    "QUOTE_CARD_INVALID_PICTURE" to stringText(R.string.error_api_quote_card_invalid_picture),
    "QUOTE_CARD_INVALID_CARD" to stringText(R.string.error_api_quote_card_invalid_card),
    "QUOTE_CARD_INVALID_PASSAGE" to stringText(R.string.error_api_quote_card_invalid_passage),
    "QUOTE_CARD_LONG_REWRITE" to stringText(R.string.error_api_quote_card_long_rewrite),
    "QUOTE_CARD_TOO_MANY_MARKS" to stringText(R.string.error_api_quote_card_too_many_marks),
    "QUOTE_CARD_INVALID_LAYOUT" to stringText(R.string.error_api_quote_card_invalid_layout),
    "QUOTE_CARD_PHOTO_FIRST" to stringText(R.string.error_api_quote_card_photo_first),
)

internal val reviewErrors = mapOf(
    "REVIEW_NOT_FOUND" to stringText(R.string.error_api_review_not_found),
    "REVIEW_TOO_LONG" to pluralText(R.plurals.error_api_review_too_long, "max"),
    "RATING_OUT_OF_RANGE" to stringText(R.string.error_api_rating_out_of_range, "min", "max"),
)
