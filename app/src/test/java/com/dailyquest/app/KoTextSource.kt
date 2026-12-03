package com.dailyquest.app

import com.dailyquest.app.data.settings.TextSource

/** 단위 테스트의 [com.dailyquest.app.data.settings.AppText]: 한국어 `strings.xml`의 문구를 그대로 쓴다([KoStrings]). */
class KoTextSource : TextSource {
    override fun get(id: Int, args: Array<out Any>): String {
        val text = KoStrings.get(NAMES.getValue(id)).replace("\\'", "'").replace("\\n", "\n")
        return if (args.isEmpty()) text else text.format(*args)
    }

    override fun language(): String = "ko"

    private companion object {
        val NAMES: Map<Int, String> = R.string::class.java.fields.associate { it.getInt(null) to it.name }
    }
}
