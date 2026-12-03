package com.dailyquest.app

import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.settings.AppText
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Test
import java.io.File

/** 영어 문구(`values-en`)가 한국어 문구와 짝이 맞는지. 빠진 글이 있으면 영어를 골라도 한국어가 나온다. */
class EnglishStringsTest {
    private fun read(dir: String) = Regex("""<string\s+name="([^"]+)"[^>]*>([\s\S]*?)</string>""")
        .findAll(File("src/main/res/$dir/strings.xml").readText(Charsets.UTF_8)).associate { it.groupValues[1] to it.groupValues[2] }

    private val ko = read("values")
    private val en = read("values-en")

    @Test fun `모든 글에 영어가 있고 한국어가 남아 있지 않다`() {
        assertEquals(ko.keys, en.keys)
        // 언어 이름 "한국어"는 영어에서도 그대로 보여 준다.
        assertEquals(setOf("language_option_korean"), en.filterValues { Regex("[가-힣]").containsMatchIn(it) }.keys)
    }

    @Test fun `값을 끼우는 자리가 두 언어에서 같다`() {
        fun slots(s: String) = Regex("""%(\d+\$)?[sd]""").findAll(s).map { it.value }.toSortedSet().toList()
        assertEquals(emptyList<String>(), ko.keys.filter { slots(ko.getValue(it)) != slots(en[it].orEmpty()) })
    }

    @Test fun `AppText는 문구에 값을 끼운다`() {
        assertEquals("신고가 접수됐어요.", AppText.get(R.string.safety_msg_reported))
        assertEquals("test101님을 차단했어요.", AppText.get(R.string.safety_msg_blocked_fmt, "test101"))
        assertEquals("스팸·광고", AppText.get(ReportReason.SPAM.labelRes))
        assertFalse(ReportReason.entries.map { it.labelRes }.let { it.size != it.toSet().size })
    }
}
