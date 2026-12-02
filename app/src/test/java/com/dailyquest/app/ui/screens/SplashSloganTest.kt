package com.dailyquest.app.ui.screens

import org.junit.Assert.assertEquals
import org.junit.Test
import java.io.File

class SplashSloganTest {
    @Test fun sloganTextIsExactlyTwoLines() {
        val xml = File("src/main/res/values/strings.xml").readText(Charsets.UTF_8)
        val m = Regex("""<string\s+name="splash_slogan">([\s\S]*?)</string>""").find(xml)
        val value = m?.groupValues?.get(1)?.trim()
        assertEquals("작은 하루들이 모여,\n더 특별한 우리", value)
        assertEquals(2, value?.lines()?.size)
    }
}
