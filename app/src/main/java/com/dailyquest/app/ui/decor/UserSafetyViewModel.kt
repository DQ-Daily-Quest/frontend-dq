package com.dailyquest.app.ui.decor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dailyquest.app.data.auth.AuthErrorMessages
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.safety.UserSafety
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

/** 열린 창. 신고는 사유를 고르는 창, 차단은 확인 창. */
enum class SafetyDialog { REPORT, BLOCK }

data class UserSafetyUiState(
    val dialog: SafetyDialog? = null,
    val reason: ReportReason? = null,
    /** 보내는 중. 확인 버튼을 막는다. */
    val sending: Boolean = false,
    /** 한 번 보여 줄 안내. 보여 준 뒤 [UserSafetyViewModel.consumeMessage]로 지운다. */
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** 차단했다. 화면은 이전 화면으로 돌아간다. */
    val blocked: Boolean = false,
)

/**
 * 다른 사람 방의 "신고하기"·"차단하기" (사용자 신고·차단 1단계).
 * 서버 API가 없으면([UserSafety.ready] false) 창은 열리지만 보내지 않고 "준비 중"을 알린다.
 */
class UserSafetyViewModel(
    private val userId: Long,
    private val name: String,
    private val safety: UserSafety,
) : ViewModel() {
    private val _ui = MutableStateFlow(UserSafetyUiState())
    val ui: StateFlow<UserSafetyUiState> = _ui.asStateFlow()

    fun openReport() = _ui.update { it.copy(dialog = SafetyDialog.REPORT, reason = null) }
    fun openBlock() = _ui.update { it.copy(dialog = SafetyDialog.BLOCK) }
    fun chooseReason(reason: ReportReason) = _ui.update { it.copy(reason = reason) }
    fun dismiss() = _ui.update { if (it.sending) it else it.copy(dialog = null) }
    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun confirmReport() {
        val reason = _ui.value.reason ?: return
        send(
            notReady = "신고 기능을 준비하고 있어요. 곧 사용할 수 있어요.",
            done = "신고했어요. 확인한 뒤 조치할게요.",
            request = { safety.report(userId, reason) },
        )
    }

    fun confirmBlock() = send(
        notReady = "차단 기능을 준비하고 있어요. 곧 사용할 수 있어요.",
        done = "${name}님을 차단했어요.",
        request = { safety.block(userId) },
        onDone = { it.copy(blocked = true) },
    )

    private fun send(
        notReady: String,
        done: String,
        request: suspend () -> ApiResult<Unit>,
        onDone: (UserSafetyUiState) -> UserSafetyUiState = { it },
    ) {
        if (_ui.value.sending) return
        if (!safety.ready) {
            _ui.update { it.copy(dialog = null, message = notReady, messageIsError = true) }
            return
        }
        _ui.update { it.copy(sending = true) }
        viewModelScope.launch {
            when (val r = request()) {
                is ApiResult.Success -> _ui.update { onDone(it.copy(sending = false, dialog = null, message = done, messageIsError = false)) }
                // 창은 닫지 않는다(다시 누를 수 있게).
                is ApiResult.Failure -> _ui.update { it.copy(sending = false, message = AuthErrorMessages.forApi(r.error), messageIsError = true) }
            }
        }
    }

    class Factory(private val userId: Long, private val name: String, private val safety: UserSafety) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = UserSafetyViewModel(userId, name, safety) as T
    }
}
