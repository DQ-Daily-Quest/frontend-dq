package com.dailyquest.app.data.remote

import okhttp3.Interceptor
import okhttp3.Response

/**
 * 모든 서버 요청에 지금 화면 언어("ko"/"en")를 `Accept-Language`로 붙인다.
 * 서버가 오늘의 미션·상품 이름처럼 서버에서 오는 글을 같은 언어로 줄 수 있게 한다(서버가 읽지 않으면 아무 일도 없다).
 * 요청마다 [language]를 다시 읽으므로 앱 안에서 언어를 바꾸면 다음 요청부터 바로 바뀐다.
 */
class LanguageInterceptor(private val language: () -> String) : Interceptor {
    override fun intercept(chain: Interceptor.Chain): Response {
        val request = chain.request()
        if (request.header(HEADER) != null) return chain.proceed(request)
        return chain.proceed(request.newBuilder().header(HEADER, language()).build())
    }

    companion object {
        const val HEADER = "Accept-Language"
    }
}
