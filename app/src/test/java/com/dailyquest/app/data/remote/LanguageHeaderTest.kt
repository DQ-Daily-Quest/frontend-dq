package com.dailyquest.app.data.remote

import com.dailyquest.app.data.auth.InMemoryTokenStore
import com.dailyquest.app.data.auth.SessionTokens
import com.dailyquest.app.data.auth.TokenPair
import com.dailyquest.app.data.remote.dto.LoginRequest
import kotlinx.coroutines.runBlocking
import okhttp3.OkHttpClient
import okhttp3.Request
import okhttp3.mockwebserver.Dispatcher
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import okhttp3.mockwebserver.RecordedRequest
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Before
import org.junit.Test

/** 서버 요청에 화면 언어가 `Accept-Language`로 붙는다(서버가 같은 언어로 글을 줄 수 있게). */
class LanguageHeaderTest {
    private lateinit var server: MockWebServer

    @Before fun setUp() { server = MockWebServer().also { it.start() } }
    @After fun tearDown() = server.shutdown()

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)
    private val me = """{"userId":1,"email":"a@b.c","nickname":"n","coins":0,"avatar":{},"streak":{"current":0,"longest":0},"stats":{"roomCount":0,"completedMissionCount":0},"createdAt":"2025-01-01T00:00:00Z"}"""
    private fun tokenBody(a: String, r: String) =
        """{"accessToken":"$a","refreshToken":"$r","expiresIn":1800,"user":{"userId":1,"nickname":"n","avatarUrl":null,"coins":0},"isNewUser":false}"""

    @Test fun `앱 API의 모든 요청에 화면 언어가 붙는다(토큰 갱신 포함)`() = runBlocking {
        // 단위 테스트의 화면 언어는 한국어다(KoTextSource).
        val tokens = SessionTokens(InMemoryTokenStore()).apply { set(TokenPair("OLD", "R1")) }
        val api = NetworkModule.createApi(tokens, {}, server.url("/api/v1/").toString())
        server.dispatcher = object : Dispatcher() {
            override fun dispatch(request: RecordedRequest) = when {
                request.path!!.endsWith("auth/refresh") -> json(tokenBody("NEW", "R2"))
                request.path!!.endsWith("auth/login") -> json(tokenBody("A", "R"))
                request.getHeader("Authorization") == "Bearer NEW" -> json(me)
                else -> MockResponse().setResponseCode(401).setHeader("Content-Type", "application/json").setBody("""{"code":"TOKEN_EXPIRED","message":"m"}""")
            }
        }
        api.me()
        api.login(LoginRequest("a@b.c", "pw"))
        assertEquals(4, server.requestCount)
        repeat(4) { assertEquals("ko", server.takeRequest().getHeader("Accept-Language")) }
    }

    @Test fun `언어를 바꾸면 다음 요청부터 바뀐 언어가 붙는다`() {
        var language = "en"
        val client = OkHttpClient.Builder().addInterceptor(LanguageInterceptor { language }).build()
        server.enqueue(MockResponse()); server.enqueue(MockResponse())
        client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()
        language = "ko"
        client.newCall(Request.Builder().url(server.url("/")).build()).execute().close()
        assertEquals("en", server.takeRequest().getHeader("Accept-Language"))
        assertEquals("ko", server.takeRequest().getHeader("Accept-Language"))
    }

    @Test fun `요청에 이미 언어가 있으면 바꾸지 않는다`() {
        val client = OkHttpClient.Builder().addInterceptor(LanguageInterceptor { "ko" }).build()
        server.enqueue(MockResponse())
        client.newCall(Request.Builder().url(server.url("/")).header("Accept-Language", "en").build()).execute().close()
        assertEquals(listOf("en"), server.takeRequest().headers.values("Accept-Language"))
    }
}
