package com.dailyquest.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test

class SplashSloganTest {
    @Test fun sloganTextIsExactlyTwoLines() {
        assertEquals("작은 하루들이 모여,\n더 특별한 우리", SPLASH_SLOGAN)
        assertEquals(2, SPLASH_SLOGAN.lines().size)
    }
}

