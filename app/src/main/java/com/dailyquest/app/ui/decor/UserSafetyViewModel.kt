package com.dailyquest.app.ui.decor

import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.safety.REPORT_DETAIL_MAX
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.data.safety.ReportTarget
import com.dailyquest.app.data.safety.SafetyErrorMessages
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
    /** 신고 설명(선택, [REPORT_DETAIL_MAX]자까지). */
    val detail: String = "",
    /** 보내는 중. 확인 버튼을 막는다. */
    val sending: Boolean = false,
    /** 한 번 보여 줄 안내. 보여 준 뒤 [UserSafetyViewModel.consumeMessage]로 지운다. */
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** 차단했다. 화면은 이전 화면으로 돌아간다. */
    val blocked: Boolean = false,
)

/**
 * 다른 사람 방의 "신고하기"·"차단하기" (사용자 신고·차단, api.md 13장).
 * 신고 대상은 사용자(`USER`). 같은 사람을 다시 신고해도 서버는 한 건으로 처리한다.
 */
class UserSafetyViewModel(
    private val userId: Long,
    private val name: String,
    private val safety: UserSafety,
) : ViewModel() {
    private val _ui = MutableStateFlow(UserSafetyUiState())
    val ui: StateFlow<UserSafetyUiState> = _ui.asStateFlow()

    fun openReport() = _ui.update { it.copy(dialog = SafetyDialog.REPORT, reason = null, detail = "") }
    fun openBlock() = _ui.update { it.copy(dialog = SafetyDialog.BLOCK) }
    fun chooseReason(reason: ReportReason) = _ui.update { it.copy(reason = reason) }
    fun editDetail(text: String) = _ui.update { it.copy(detail = text.take(REPORT_DETAIL_MAX)) }
    fun dismiss() = _ui.update { if (it.sending) it else it.copy(dialog = null) }
    fun consumeMessage() = _ui.update { it.copy(message = null) }

    fun confirmReport() {
        val s = _ui.value
        val reason = s.reason ?: return
        send(done = REPORTED) { safety.report(ReportTarget.USER, userId, reason, s.detail) }
    }

    fun confirmBlock() = send(done = "${name}님을 차단했어요.", onDone = { it.copy(blocked = true) }) { safety.block(userId) }

    private fun send(
        done: String,
        onDone: (UserSafetyUiState) -> UserSafetyUiState = { it },
        request: suspend () -> ApiResult<Unit>,
    ) {
        if (_ui.value.sending) return
        _ui.update { it.copy(sending = true) }
        viewModelScope.launch {
            when (val r = request()) {
                is ApiResult.Success -> _ui.update { onDone(it.copy(sending = false, dialog = null, message = done, messageIsError = false)) }
                // 창은 닫지 않는다(다시 누를 수 있게).
                is ApiResult.Failure -> _ui.update { it.copy(sending = false, message = SafetyErrorMessages.forApi(r.error), messageIsError = true) }
            }
        }
    }

    companion object {
        /** 신고 처리 결과는 앱에 오지 않으므로 접수됐다고만 알린다(api.md 13.1). */
        const val REPORTED = "신고가 접수됐어요."
    }

    class Factory(private val userId: Long, private val name: String, private val safety: UserSafety) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T = UserSafetyViewModel(userId, name, safety) as T
    }
}
