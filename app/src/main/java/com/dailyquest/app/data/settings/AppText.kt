package com.dailyquest.app.data.settings

import android.content.Context
import android.content.res.Configuration
import androidx.annotation.StringRes
import androidx.appcompat.app.AppCompatDelegate
import java.util.ServiceLoader

/** 문구를 꺼내는 곳. 앱은 [AndroidTextSource], 단위 테스트는 한국어 `strings.xml`을 읽는 것을 쓴다. */
interface TextSource {
    fun get(@StringRes id: Int, args: Array<out Any>): String
}

/**
 * 화면(Compose)이 아닌 곳(오류 안내, 입력 검사, 뷰모델 알림)에서 지금 앱 언어의 문구를 꺼낸다. 화면에서는 `stringResource`를 쓴다.
 * 꺼낸 순간의 언어로 정해지므로, 잠깐 보였다 사라지는 안내에만 쓴다.
 */
object AppText {
    @Volatile private var source: TextSource? = null

    /** 앱이 시작할 때 한 번([com.dailyquest.app.DQApplication]). */
    fun install(context: Context) { source = AndroidTextSource(context.applicationContext) }

    fun get(@StringRes id: Int, vararg args: Any): String = current().get(id, args)

    // 단위 테스트에는 앱 시작이 없어서 테스트 쪽 구현을 찾는다(app/src/test/resources/META-INF/services). 앱에는 이 파일이 없다.
    private fun current(): TextSource = source
        ?: (ServiceLoader.load(TextSource::class.java).firstOrNull() ?: error("AppText.install이 필요하다")).also { source = it }
}

/** 지금 앱 언어의 문구. 앱 언어를 정하지 않았으면 화면과 같게 휴대폰 언어를 따른다. */
private class AndroidTextSource(private val app: Context) : TextSource {
    override fun get(id: Int, args: Array<out Any>): String {
        val locale = AppCompatDelegate.getApplicationLocales()[0]
        val context = if (locale == null) app
        else app.createConfigurationContext(Configuration(app.resources.configuration).apply { setLocale(locale) })
        return if (args.isEmpty()) context.getString(id) else context.getString(id, *args)
    }
}
