package com.dailyquest.app.i18n

import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.File

class LocalizationResourceTest {

    private val valuesFile = File("src/main/res/values/strings.xml")
    private val valuesEnFile = File("src/main/res/values-en/strings.xml")

    @Test
    fun koreanAndEnglishStringFilesExist() {
        assertTrue("Korean strings.xml is missing", valuesFile.exists())
        assertTrue("English strings.xml is missing", valuesEnFile.exists())
    }

    @Test
    fun keySetsMatchBetweenKoreanAndEnglish() {
        val ko = parse(valuesFile)
        val en = parse(valuesEnFile)
        assertEquals("String key sets must match", ko.keys, en.keys)
    }

    @Test
    fun formatPlaceholdersMatchBetweenKoreanAndEnglish() {
        val ko = parse(valuesFile)
        val en = parse(valuesEnFile)
        for (key in ko.keys) {
            val koPlaceholders = placeholders(ko.getValue(key))
            val enPlaceholders = placeholders(en.getValue(key))
            assertEquals("Placeholder mismatch for key=$key", koPlaceholders, enPlaceholders)
        }
    }

    private fun parse(file: File): Map<String, String> {
        val text = file.readText(Charsets.UTF_8)
        val regex = Regex("""<string\s+name="([^"]+)">([\s\S]*?)</string>""")
        return regex.findAll(text).associate { m ->
            val name = m.groupValues[1]
            val value = m.groupValues[2].trim()
            name to value
        }
    }

    private fun placeholders(value: String): List<String> {
        val regex = Regex("""%(?:\d+\$)?[ds]""")
        return regex.findAll(value).map { it.value.replace(Regex("""\d+\$"""), "") }.toList()
    }
}