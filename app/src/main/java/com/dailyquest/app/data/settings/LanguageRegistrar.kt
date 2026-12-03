package com.dailyquest.app.data.settings

import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.data.remote.ApiResult
import kotlinx.coroutines.CoroutineScope
import kotlinx.coroutines.Job
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.distinctUntilChanged
import kotlinx.coroutines.flow.filter
import kotlinx.coroutines.flow.map
import kotlinx.coroutines.launch

/**
 * 지금 화면 언어를 로그인한 계정에 저장한다(PUT /users/me/language, api.md 3.8).
 * 서버는 알림을 만들 때 받는 사람의 이 언어로 푸시·알림 글을 만든다. 다른 사람의 행동으로 생기는 알림이라 요청 헤더로는 알 수 없다.
 * - 로그인·계정 변경·앱 복귀([sync]) 때 보낸다. 앱 안이나 휴대폰 설정에서 언어를 바꾸면 화면이 다시 열리며 앱 복귀와 같은 경로로 보낸다.
 * - 같은 계정에 같은 언어를 이미 보냈으면 다시 보내지 않는다. 실패하면 다음 시점에 다시 보낸다(자동 반복 없음).
 * - 로그아웃하면 기록을 비워 다음 로그인(같은 계정 포함)에서 다시 보낸다.
 */
class LanguageRegistrar(
    private val send: suspend (String) -> ApiResult<Unit>,
    session: StateFlow<SessionState>,
    private val language: () -> String,
    private val scope: CoroutineScope,
) {
    private val sessionState = session
    private var saved: Pair<Long, String>? = null
    private var generation = 0
    private var job: Job? = null

    init {
        scope.launch {
            session
                .filter { it is SessionState.Authenticated || it is SessionState.Unauthenticated }
                .map { (it as? SessionState.Authenticated)?.profile?.userId }
                .distinctUntilChanged()
                .collect {
                    generation++
                    job?.cancel()
                    saved = null
                    sync()
                }
        }
    }

    /** 로그인된 상태에서만 동작한다. */
    fun sync() {
        val userId = (sessionState.value as? SessionState.Authenticated)?.profile?.userId ?: return
        val lang = language()
        if (saved == userId to lang) return
        val gen = ++generation
        job?.cancel()
        job = scope.launch {
            val r = send(lang)
            if (gen != generation) return@launch
            if (r is ApiResult.Success) saved = userId to lang
        }
    }
}
