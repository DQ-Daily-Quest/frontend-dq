package com.dailyquest.app.data.safety

import com.dailyquest.app.data.auth.InMemoryTokenStore
import com.dailyquest.app.data.auth.SessionTokens
import com.dailyquest.app.data.auth.TokenPair
import com.dailyquest.app.data.mission.MissionTime
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.remote.NetworkModule
import kotlinx.coroutines.runBlocking
import kotlinx.serialization.json.Json
import kotlinx.serialization.json.jsonObject
import kotlinx.serialization.json.jsonPrimitive
import okhttp3.mockwebserver.MockResponse
import okhttp3.mockwebserver.MockWebServer
import org.junit.After
import org.junit.Assert.assertEquals
import org.junit.Assert.assertFalse
import org.junit.Assert.assertTrue
import org.junit.Before
import org.junit.Test

/** 신고·차단 서버 호출 (api.md 13장, v0.21). */
class UserSafetyRepositoryTest {
    private lateinit var server: MockWebServer
    private lateinit var repo: UserSafetyRepository

    @Before fun setUp() {
        server = MockWebServer()
        server.start()
        val api = NetworkModule.createApi(SessionTokens(InMemoryTokenStore(TokenPair("A", "R"))), {}, server.url("/api/v1/").newBuilder().host("127.0.0.1").build().toString())
        repo = UserSafetyRepository(api)
    }

    @After fun tearDown() = server.shutdown()

    private fun json(body: String) = MockResponse().setHeader("Content-Type", "application/json").setBody(body)

    @Test fun `신고는 대상·사유·설명을 보낸다`() = runBlocking {
        server.enqueue(json("""{"reportId":3,"targetType":"USER","targetId":8,"reason":"HARASSMENT","createdAt":"2026-12-01T12:00:00Z"}""").setResponseCode(201))
        val r = repo.report(ReportTarget.USER, 8, ReportReason.HARASSMENT, "  계속 괴롭혀요 ")
        assertTrue(r is ApiResult.Success)
        val req = server.takeRequest()
        assertEquals("POST", req.method)
        assertEquals("/api/v1/reports", req.path)
        val body = Json.parseToJsonElement(req.body.readUtf8()).jsonObject
        assertEquals("USER", body["targetType"]!!.jsonPrimitive.content)
        assertEquals(8L, body["targetId"]!!.jsonPrimitive.content.toLong())
        assertEquals("HARASSMENT", body["reason"]!!.jsonPrimitive.content)
        assertEquals("앞뒤 공백은 지운다", "계속 괴롭혀요", body["detail"]!!.jsonPrimitive.content)
    }

    @Test fun `설명이 비어 있으면 보내지 않고, 500자를 넘으면 자른다`() = runBlocking {
        server.enqueue(json("""{"reportId":1,"targetType":"PROOF","targetId":55,"reason":"SPAM"}""").setResponseCode(201))
        server.enqueue(json("""{"reportId":2,"targetType":"PROOF","targetId":55,"reason":"SPAM"}""").setResponseCode(201))
        repo.report(ReportTarget.PROOF, 55, ReportReason.SPAM, "   ")
        repo.report(ReportTarget.PROOF, 55, ReportReason.SPAM, "가".repeat(600))
        val first = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertFalse(first.containsKey("detail"))
        val second = Json.parseToJsonElement(server.takeRequest().body.readUtf8()).jsonObject
        assertEquals(REPORT_DETAIL_MAX, second["detail"]!!.jsonPrimitive.content.length)
    }

    @Test fun `서버 사유 값 8개`() {
        assertEquals(
            listOf("SPAM", "SEXUAL", "VIOLENCE", "HARASSMENT", "HATE", "ILLEGAL", "PRIVACY", "OTHER"),
            ReportReason.entries.map { it.code },
        )
    }

    @Test fun `차단·해제·목록`() = runBlocking {
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(MockResponse().setResponseCode(204))
        server.enqueue(json("""[{"userId":7,"nickname":"상대","avatar":{"skin":1},"blockedAt":"2026-12-01T12:00:00Z"}]"""))
        assertTrue(repo.block(7) is ApiResult.Success)
        assertTrue(repo.unblock(7) is ApiResult.Success)
        val list = (repo.blocks() as ApiResult.Success).value
        server.takeRequest().let { assertEquals("PUT", it.method); assertEquals("/api/v1/users/me/blocks/7", it.path) }
        server.takeRequest().let { assertEquals("DELETE", it.method); assertEquals("/api/v1/users/me/blocks/7", it.path) }
        server.takeRequest().let { assertEquals("GET", it.method); assertEquals("/api/v1/users/me/blocks", it.path) }
        assertEquals(listOf(7L to "상대"), list.map { it.userId to it.nickname })
        assertEquals(1L, list.single().avatar?.skin)
    }

    @Test fun `실서버 응답 모양을 읽는다`() = runBlocking {
        // 2026-12-02 실서버(v0.21) 응답 그대로: 착용 7칸, 소수점 6자리 시각
        server.enqueue(json("""[{"userId":16,"nickname":"test101","avatar":{"hair":98,"eyes":87,"skin":84,"top":109,"bottom":115,"shoes":129,"hat":131},"blockedAt":"2026-12-02T05:08:34.716759Z"}]"""))
        server.enqueue(json("""{"reportId":1,"targetType":"USER","targetId":16,"reason":"OTHER","createdAt":"2026-12-02T05:08:38.111347747Z"}""").setResponseCode(201))
        val u = (repo.blocks() as ApiResult.Success).value.single()
        assertEquals(16L, u.userId)
        assertEquals(131L, u.avatar?.hat)
        val blockedAtMs = MissionTime.parse(u.blockedAt)!!
        assertEquals(MissionTime.KstDate(2026, 12, 2, 2), MissionTime.kstDate(blockedAtMs))
        assertTrue(repo.report(ReportTarget.USER, 16, ReportReason.OTHER, "확인") is ApiResult.Success)
    }

    @Test fun `오류 안내`() = runBlocking {
        server.enqueue(json("""{"code":"CANNOT_REPORT_SELF","message":"x"}""").setResponseCode(409))
        server.enqueue(json("""{"code":"CANNOT_BLOCK_SELF","message":"x"}""").setResponseCode(409))
        server.enqueue(json("""{"code":"USER_NOT_FOUND","message":"x"}""").setResponseCode(404))
        server.enqueue(json("""{"code":"FORBIDDEN","message":"x"}""").setResponseCode(403))
        fun msg(r: ApiResult<*>) = SafetyErrorMessages.forApi((r as ApiResult.Failure).error)
        assertEquals("내가 올린 것은 신고할 수 없어요.", msg(repo.report(ReportTarget.USER, 1, ReportReason.OTHER)))
        assertEquals("나는 차단할 수 없어요.", msg(repo.block(1)))
        assertEquals("사용자를 찾을 수 없어요. 탈퇴했을 수 있어요.", msg(repo.block(404)))
        assertEquals("볼 수 없는 내용이라 신고할 수 없어요.", msg(repo.report(ReportTarget.ROOM, 9, ReportReason.SPAM)))
    }
}
