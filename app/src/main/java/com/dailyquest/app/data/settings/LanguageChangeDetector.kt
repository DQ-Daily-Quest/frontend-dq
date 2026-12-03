package com.dailyquest.app.data.settings

/**
 * 화면 언어가 바뀌었는지 알려 준다. 서버는 화면 언어(`Accept-Language`)로 오늘의 미션 내용과 상품 이름을 주므로,
 * 언어가 바뀌면 받아 둔 목록을 다시 받아야 한다.
 * 언어를 바꾸면 화면(Activity)이 다시 만들어져 화면 안의 기록은 사라지므로 앱 범위([com.dailyquest.app.data.auth.AppContainer])에 하나 둔다.
 */
class LanguageChangeDetector {
    private var last: String? = null

    /** [language]가 지난번과 다르면 true. 처음 본 언어는 바뀐 것으로 치지 않는다. */
    @Synchronized
    fun changed(language: String): Boolean {
        val changed = last != null && last != language
        last = language
        return changed
    }
}
