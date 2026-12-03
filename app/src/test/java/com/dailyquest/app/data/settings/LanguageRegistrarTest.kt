package com.dailyquest.app.data.settings

import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.data.auth.UserProfile
import com.dailyquest.app.data.remote.ApiException
import com.dailyquest.app.data.remote.ApiResult
import kotlinx.coroutines.ExperimentalCoroutinesApi
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.test.StandardTestDispatcher
import kotlinx.coroutines.test.TestScope
import kotlinx.coroutines.test.advanceUntilIdle
import kotlinx.coroutines.test.runTest
import org.junit.Assert.assertEquals
import org.junit.Assert.assertTrue
import org.junit.Test
import java.io.IOException

/** 화면 언어를 로그인한 계정에 저장한다(PUT /users/me/language). */
@OptIn(ExperimentalCoroutinesApi::class)
class LanguageRegistrarTest {
    private fun profile(id: Long) = SessionState.Authenticated(UserProfile(id, null, "n", 0, 0, 0, 0, 0))

    private class Env(val sent: MutableList<String>, val session: MutableStateFlow<SessionState>, val reg: LanguageRegistrar) {
        var language = "ko"
        var fail = false
    }

    private fun TestScope.env(initial: SessionState): Env {
        val sent = mutableListOf<String>()
        val session = MutableStateFlow(initial)
        lateinit var e: Env
        val reg = LanguageRegistrar(
            send = { sent += it; if (e.fail) ApiResult.Failure(ApiException.Network(IOException("offline"))) else ApiResult.Success(Unit) },
            session = session,
            language = { e.language },
            scope = TestScope(StandardTestDispatcher(testScheduler)),
        )
        e = Env(sent, session, reg)
        return e
    }

    @Test fun `로그인하면 보내고 로그아웃 상태에서는 보내지 않는다`() = runTest {
        val e = env(SessionState.Unauthenticated())
        e.reg.sync(); advanceUntilIdle()
        assertTrue(e.sent.isEmpty())
        e.session.value = profile(1); advanceUntilIdle()
        assertEquals(listOf("ko"), e.sent)
    }

    @Test fun `같은 계정 같은 언어는 다시 보내지 않고 언어가 바뀌면 보낸다`() = runTest {
        val e = env(profile(1)); advanceUntilIdle()
        e.reg.sync(); e.reg.sync(); advanceUntilIdle()
        assertEquals(listOf("ko"), e.sent)
        e.language = "en"
        e.reg.sync(); advanceUntilIdle()
        e.reg.sync(); advanceUntilIdle()
        assertEquals(listOf("ko", "en"), e.sent)
    }

    @Test fun `실패하면 다음 때 다시 보낸다`() = runTest {
        val e = env(profile(1)); e.fail = true; advanceUntilIdle()
        e.fail = false
        e.reg.sync(); advanceUntilIdle()
        e.reg.sync(); advanceUntilIdle()
        assertEquals(listOf("ko", "ko"), e.sent)
    }

    @Test fun `계정을 바꾸거나 다시 로그인하면 계정마다 다시 보낸다`() = runTest {
        val e = env(profile(1)); advanceUntilIdle()
        e.session.value = profile(2); advanceUntilIdle()
        assertEquals(2, e.sent.size)
        e.session.value = SessionState.Unauthenticated(); advanceUntilIdle()
        e.session.value = profile(2); advanceUntilIdle()
        assertEquals(3, e.sent.size)
    }
}
