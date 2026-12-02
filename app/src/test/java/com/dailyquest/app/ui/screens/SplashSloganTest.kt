package com.dailyquest.app.ui.screens

import com.dailyquest.app.KoStrings
import org.junit.Assert.assertEquals
import org.junit.Test

class SplashSloganTest {
    @Test fun sloganTextIsExactlyTwoLines() {
        val value = KoStrings.get("splash_slogan")
        assertEquals("작은 하루들이 모여,\n더 특별한 우리", value)
        assertEquals(2, value.lines().size)
    }
}
