package com.novelrealm.mobile.feature.settings.storage

import org.junit.Assert.assertEquals
import org.junit.Test

class FileSizeTest {
    @Test
    fun aSizeIsWrittenInFrenchUnitsWithADecimalCommaUnderTen() {
        assertEquals("0 o", fileSize(0))
        assertEquals("999 o", fileSize(999))
        assertEquals("1,5 Ko", fileSize(1_500))
        assertEquals("683 Mo", fileSize(683_000_000))
        assertEquals("2,1 Go", fileSize(2_100_000_000))
        assertEquals("2 Go", fileSize(2_000_000_000))
    }
}
