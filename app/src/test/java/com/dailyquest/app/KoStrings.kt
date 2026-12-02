package com.dailyquest.app

import java.io.File

/**
 * 한국어 문구(`res/values/strings.xml`)를 단위 테스트에서 읽는다.
 * 뷰모델은 문구 대신 코드값을 넘기고 화면이 문구로 바꾸므로, 사용자에게 보이는 글은 여기서 확인한다.
 * 줄바꿈은 LF로 맞춘다(Windows에서는 파일이 CRLF로 풀릴 수 있다).
 */
object KoStrings {
    private val xml = File("src/main/res/values/strings.xml").readText(Charsets.UTF_8).replace("\r\n", "\n")

    fun get(name: String): String =
        Regex("""<string\s+name="${Regex.escape(name)}">([\s\S]*?)</string>""").find(xml)?.groupValues?.get(1)?.trim()
            ?: error("strings.xml에 $name 이 없다")
}
