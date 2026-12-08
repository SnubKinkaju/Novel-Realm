package com.novelrealm.baselineprofile.screen

import androidx.test.uiautomator.By
import androidx.test.uiautomator.UiDevice
import androidx.test.uiautomator.Until
import com.novelrealm.baselineprofile.journey.CONTENT_TIMEOUT_MS
import com.novelrealm.baselineprofile.journey.NOVEL_RESUME
import com.novelrealm.baselineprofile.journey.READER_TEXT
import com.novelrealm.baselineprofile.journey.TEXT_FIELD
import com.novelrealm.baselineprofile.journey.await
import com.novelrealm.baselineprofile.journey.backTo
import com.novelrealm.baselineprofile.journey.clickUntil
import com.novelrealm.baselineprofile.journey.mainScrollable
import java.util.regex.Pattern

private val FIRST_CHAPTER = By.text(Pattern.compile("(Chapitre|Chapter) 1\\D.*"))
private val CHAPTER = By.text(Pattern.compile("(Chapitre|Chapter) \\d+.*"))
private val REVIEWS = By.text(Pattern.compile("Avis( · .*)?"))
private val WRITE_REVIEW = By.desc(Pattern.compile("Écrire un avis|Modifier mon avis"))
private val SPOILER = By.text("Afficher")
private val RATING = By.text("Votre note")
private val FOUR_STARS = By.desc("4 étoiles")

private const val CHAPTER_FLINGS = 4
private const val REVIEW_DRAFT = "Benchmark draft, never published"

/** Flings the chapter list of a novel page down and back up: a long novel holds thousands of rows. */
fun UiDevice.scrollChapters() = flingBoth(CHAPTER_FLINGS) { mainScrollable("the chapters of the novel") }

/** Long-presses the first chapter row, which selects it, selects every chapter, and leaves the selection. */
fun UiDevice.selectChapters() {
    await(CHAPTER, "a chapter row").longClick()
    await(SELECTION_EXIT, "the selection of the chapters")
    await(SELECT_ALL, "the selection of every chapter").click()
    backTo(NOVEL_RESUME, "the novel page")
}

/** Opens the first chapter of the novel page, at the position where its reading stopped. */
fun UiDevice.openFirstChapter() {
    clickUntil(READER_TEXT, "the first chapter") { findObject(FIRST_CHAPTER) }
}

/** Opens the reviews of the novel and shows a hidden spoiler if one is there. */
fun UiDevice.openReviews() {
    clickUntil(WRITE_REVIEW, "the reviews") { findObject(REVIEWS) }
    findObject(SPOILER)?.click()
    waitForIdle()
}

/** Leaves the reviews for the novel page. */
fun UiDevice.closeReviews() = backTo(NOVEL_RESUME, "the novel page")

/** Opens the writing of a review, rates and types it, then goes back without publishing anything. */
fun UiDevice.draftReview() {
    clickUntil(RATING, "the writing of a review") { findObject(WRITE_REVIEW) }
    findObject(FOUR_STARS).click()
    await(TEXT_FIELD, "the comment of the review").text = REVIEW_DRAFT
    backTo(WRITE_REVIEW, "the reviews")
    check(wait(Until.gone(RATING), CONTENT_TIMEOUT_MS)) { "The writing of the review stays open" }
}
