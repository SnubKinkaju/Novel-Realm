package com.novelrealm.mobile.core.data.cardprint.arrangement

import com.novelrealm.mobile.core.data.cardprint.drafting.CardEdit
import com.novelrealm.mobile.core.data.cardprint.drafting.apply
import com.novelrealm.mobile.core.data.quotecard.CardLayer
import com.novelrealm.mobile.core.data.quotecard.CardLook
import com.novelrealm.mobile.core.data.quotecard.CardTemplateId
import com.novelrealm.mobile.core.data.quotecard.LayerPlacement
import com.novelrealm.mobile.core.data.quotecard.QuoteCard
import com.novelrealm.mobile.core.data.quotecard.QuoteCardStore
import org.junit.Assert.assertEquals
import org.junit.Assert.assertNull
import org.junit.Assert.assertTrue
import org.junit.Test

class CardArrangementTest {
    private val card = LayerBox(0f, 0f, 1080f, 1350f)
    private val safe = CardArrangement.safeArea(card)
    private val block = LayerBox(200f, 300f, 600f, 400f)

    @Test
    fun theSafeAreaKeepsTheSameMarginOnEverySideWhateverTheRatio() {
        val story = CardArrangement.safeArea(LayerBox(0f, 0f, 1080f, 1920f))
        val wide = CardArrangement.safeArea(LayerBox(0f, 0f, 1920f, 1080f))

        assertBox(LayerBox(64.8f, 64.8f, 1015.2f, 1285.2f), safe)
        assertBox(LayerBox(64.8f, 64.8f, 1015.2f, 1855.2f), story)
        assertBox(LayerBox(64.8f, 64.8f, 1855.2f, 1015.2f), wide)
    }

    @Test
    fun aBlockMovedOnAStoryStopsAtTheMarginNotAtTheRowsOfTheStoryBars() {
        val area = CardArrangement.safeArea(LayerBox(0f, 0f, 1080f, 1920f))

        val up = CardArrangement.clamp(block.shifted(0f, -1000f), area)
        val down = CardArrangement.clamp(block.shifted(0f, 3000f), area)
        val left = CardArrangement.clamp(block.shifted(-1000f, 0f), area)

        assertEquals(left.left, up.top, DELTA)
        assertEquals(left.left, 1920f - down.bottom, DELTA)
    }

    @Test
    fun theRowsOfTheStoryBarsAreGuidesAndExistOnlyOnAStory() {
        val story = LayerBox(0f, 0f, 1080f, 1920f)
        val rows = CardArrangement.storyArea(story, 200, 200)
        val guides = CardArrangement.guides(story, CardArrangement.safeArea(story), emptyList(), rows)

        val snapped = CardArrangement.snap(block.shifted(0f, 200f - block.top + 5f), guides, 8f)

        assertBox(LayerBox(0f, 200f, 1080f, 1720f), checkNotNull(rows))
        assertNull(CardArrangement.storyArea(card, 0, 0))
        assertEquals(200f, snapped.box.top, DELTA)
        assertEquals(200f, snapped.y)
    }

    @Test
    fun aBlockPushedPastAnEdgeIsBroughtBackInsideTheSafeArea() {
        val pushed = block.shifted(-500f, 2000f)

        assertBox(LayerBox(safe.left, safe.bottom - 100f, safe.left + 400f, safe.bottom),
            CardArrangement.clamp(pushed, safe))
        assertBox(block, CardArrangement.clamp(block, safe))
    }

    @Test
    fun aBlockWiderThanTheSafeAreaIsCentredOnIt() {
        val wide = LayerBox(0f, 300f, 1080f, 400f).centred(540f, 350f, 1.2f)

        assertEquals(safe.centerX, CardArrangement.clamp(wide, safe).centerX, DELTA)
    }

    @Test
    fun aBlockSnapsToTheNearestGuideWithinReachByAnEdgeOrItsCentre() {
        val guides = CardArrangement.guides(card, safe, emptyList())
        val nearCentre = block.shifted(540f - block.centerX + 6f, 0f)

        val snapped = CardArrangement.snap(nearCentre, guides, 8f)

        assertEquals(540f, snapped.box.centerX, DELTA)
        assertEquals(540f, snapped.x)
        assertNull(snapped.y)
    }

    @Test
    fun aBlockSnapsToTheEdgesOfTheOtherBlocksAndNotBeyondReach() {
        val other = LayerBox(300f, 800f, 700f, 900f)
        val guides = CardArrangement.guides(card, safe, listOf(other))

        val aligned = CardArrangement.snap(block.shifted(0f, 900f - 300f - 5f), guides, 8f)
        val far = CardArrangement.snap(block.shifted(0f, 900f - 300f - 20f), guides, 8f)

        assertEquals(900f, aligned.box.top, DELTA)
        assertEquals(900f, aligned.y)
        assertNull(far.y)
    }

    @Test
    fun aPinchStaysWithinItsLimitsAndTheSafeArea() {
        assertEquals(CardArrangement.MIN_SCALE, CardArrangement.scale(0.1f, block, safe), DELTA)
        assertEquals(CardArrangement.MAX_SCALE, CardArrangement.scale(9f, LayerBox(0f, 0f, 100f, 50f), safe), DELTA)
        assertEquals(safe.width / 900f, CardArrangement.scale(9f, LayerBox(0f, 0f, 900f, 100f), safe), DELTA)
    }

    @Test
    fun aPlacementIsAShareOfTheSafeAreaSoItSurvivesAChangeOfRatio() {
        val placement = CardArrangement.placement(block, 1.5f, safe)
        val story = CardArrangement.safeArea(LayerBox(0f, 0f, 1080f, 1920f))

        val placed = CardArrangement.place(block, placement, story)

        assertEquals((400f - safe.left) / safe.width, placement.x, DELTA)
        assertEquals((350f - safe.top) / safe.height, placement.y, DELTA)
        assertEquals(story.left + story.width * placement.x, placed.centerX, DELTA)
        assertEquals(story.top + story.height * placement.y, placed.centerY, DELTA)
        assertEquals(600f, placed.width, DELTA)
    }

    @Test
    fun aChangeOfRatioPinsEveryBlockWithItsHeightAsAShareOfTheSafeArea() {
        val title = LayerBox(100f, 70f, 500f, 120f)
        val story = CardArrangement.safeArea(LayerBox(0f, 0f, 1080f, 1920f))
        val pinned = CardArrangement.pinned(mapOf(CardLayer.TITLE to title, CardLayer.BODY to block), safe)
        val larger = block.centred(block.centerX, block.centerY, 1.6f)

        val body = CardArrangement.place(larger, pinned[CardLayer.BODY], story)
        val heading = CardArrangement.place(title, pinned[CardLayer.TITLE], story)

        assertEquals(block.height / safe.height * story.height, body.height, DELTA)
        assertTrue(heading.bottom < body.top)
    }

    @Test
    fun aBlockWithoutPlacementStaysWhereTheTemplateSetsIt() {
        assertEquals(block, CardArrangement.place(block, null, safe))
    }

    @Test
    fun thePositionsTravelWithTheCardThroughItsJson() {
        val moved = QuoteCard(CardLook(CardTemplateId.PAGE))
            .apply(CardEdit.Place(CardLayer.TITLE, LayerPlacement(0.5f, 0.1f, 1.25f)), "")
            .apply(CardEdit.Place(CardLayer.READER, LayerPlacement(0.8f, 0.9f)), "")
        val json = QuoteCardStore.json.encodeToString(QuoteCard.serializer(), moved)

        assertEquals(moved, QuoteCardStore.json.decodeFromString(QuoteCard.serializer(), json))
        assertEquals(emptyMap<CardLayer, LayerPlacement>(), QuoteCardStore.json.decodeFromString(
            QuoteCard.serializer(), """{"look":{"template":"PAGE"}}""").layout)
    }

    @Test
    fun aBlockPutBackOrAResetGivesTheTemplateLayoutBack() {
        val moved = QuoteCard(CardLook(CardTemplateId.PAGE))
            .apply(CardEdit.Place(CardLayer.TITLE, LayerPlacement(0.5f, 0.1f)), "")
            .apply(CardEdit.Place(CardLayer.BODY, LayerPlacement(0.5f, 0.5f)), "")

        assertEquals(setOf(CardLayer.BODY), moved.apply(CardEdit.Place(CardLayer.TITLE, null), "").layout.keys)
        assertEquals(emptyMap<CardLayer, LayerPlacement>(), moved.apply(CardEdit.ResetLayout, "").layout)
    }

    private fun assertBox(expected: LayerBox, actual: LayerBox) {
        assertEquals(expected.left, actual.left, DELTA)
        assertEquals(expected.top, actual.top, DELTA)
        assertEquals(expected.right, actual.right, DELTA)
        assertEquals(expected.bottom, actual.bottom, DELTA)
    }

    private companion object {
        const val DELTA = 0.01f
    }
}
