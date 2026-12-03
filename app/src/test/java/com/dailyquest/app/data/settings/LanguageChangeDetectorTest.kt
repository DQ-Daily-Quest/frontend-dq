package com.dailyquest.app.data.settings

import org.junit.Assert.assertEquals
import org.junit.Test

class LanguageChangeDetectorTest {
    @Test fun `처음 본 언어는 바뀐 것이 아니고 다른 언어가 오면 한 번만 바뀐 것이다`() {
        val d = LanguageChangeDetector()
        assertEquals(
            listOf(false, false, true, false, true),
            listOf("ko", "ko", "en", "en", "ko").map { d.changed(it) },
        )
    }
}
