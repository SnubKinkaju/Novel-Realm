package com.novelrealm.mobile.core.ui.date

import com.novelrealm.mobile.R
import com.novelrealm.mobile.core.designsystem.text.UiText
import java.time.LocalDate
import java.time.ZoneOffset
import org.junit.Assert.assertEquals
import org.junit.Test

class ChatTimeTest {
    private val day = LocalDay(LocalDate.parse("2026-12-06"), ZoneOffset.UTC, patterns = frenchPatterns)

    @Test
    fun dividersNameTheDayAndTheTimeInFrench() {
        assertEquals(UiText.Resource(R.string.ui_chat_today_label, listOf("14:32")),
            chatDividerLabel("2026-12-06T14:32:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_yesterday_label, listOf("09:10")),
            chatDividerLabel("2026-12-05T09:10:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_date_time_label, listOf("mardi", "18:05")),
            chatDividerLabel("2026-12-01T18:05:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_date_time_label, listOf("3 nov.", "18:05")),
            chatDividerLabel("2026-11-03T18:05:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_date_time_label, listOf("3 déc. 2025", "18:05")),
            chatDividerLabel("2025-12-03T18:05:00Z", day))
        assertEquals(UiText.Raw(""), chatDividerLabel(null, day))
    }

    @Test
    fun theListShowsTheShortestUsefulTime() {
        assertEquals(UiText.Raw("14:32"), chatListTime("2026-12-06T14:32:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_date_yesterday_label), chatListTime("2026-12-05T09:10:00Z", day))
        assertEquals(UiText.Raw("mar."), chatListTime("2026-12-01T18:05:00Z", day))
        assertEquals(UiText.Raw("3 nov."), chatListTime("2026-11-03T18:05:00Z", day))
        assertEquals(UiText.Raw("3 déc. 2025"), chatListTime("2025-12-03T18:05:00Z", day))
    }

    @Test
    fun theMenuSaysWhenAMessageWasSent() {
        assertEquals(UiText.Resource(R.string.ui_chat_sent_today_label, listOf("14:32")),
            chatSentLabel("2026-12-06T14:32:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_sent_yesterday_label, listOf("09:10")),
            chatSentLabel("2026-12-05T09:10:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_sent_date_label, listOf("1 déc.", "18:05")),
            chatSentLabel("2026-12-01T18:05:00Z", day))
        assertEquals(UiText.Resource(R.string.ui_chat_sending_state), chatSentLabel(null, day))
        assertEquals("14:32", chatClock("2026-12-06T14:32:00Z", day))
    }
}
