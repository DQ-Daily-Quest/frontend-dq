package com.dailyquest.app.ui.safety

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dailyquest.app.data.auth.AppContainer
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

/** 열린 창: 신고(사유 고르기) 또는 차단(확인). */
sealed interface SafetyRequest {
    /** [title]은 창 제목("OO님을 신고할까요?", "이 인증을 신고할까요?" 등). */
    data class Report(val target: ReportTarget, val targetId: Long, val title: String) : SafetyRequest
    data class Block(val userId: Long, val name: String) : SafetyRequest
}

/** 서버가 받아 준 일. 화면은 이것을 보고 이전 화면으로 돌아가는 등 할 일을 한다. */
sealed interface SafetyDone {
    data class Reported(val target: ReportTarget, val targetId: Long) : SafetyDone
    data class Blocked(val userId: Long) : SafetyDone
}

data class SafetyUiState(
    val request: SafetyRequest? = null,
    val reason: ReportReason? = null,
    /** 신고 설명(선택, [REPORT_DETAIL_MAX]자까지). */
    val detail: String = "",
    /** 보내는 중. 확인 버튼을 막는다. */
    val sending: Boolean = false,
    /** 한 번 보여 줄 안내. 보여 준 뒤 [SafetyViewModel.consumeMessage]로 지운다. */
    val message: String? = null,
    val messageIsError: Boolean = false,
    /** 한 번 처리할 결과. 처리한 뒤 [SafetyViewModel.consumeDone]으로 지운다. */
    val done: SafetyDone? = null,
)

/**
 * 신고·차단 (사용자 신고·차단, api.md 13장). 사람 방·인증 상세·피드·방 메뉴가 함께 쓴다. 창은 [SafetyDialogs]가 그린다.
 * - 인증을 신고하거나 사람을 차단하면 그 인증(들)이 내 피드·승인 대기에서 빠지므로 [onChanged]로 목록을 다시 받게 한다.
 * - 실패하면 창을 그대로 두고 빨간 알림(다시 누를 수 있게).
 */
class SafetyViewModel(
    private val safety: UserSafety,
    private val onChanged: () -> Unit = {},
) : ViewModel() {
    private val _ui = MutableStateFlow(SafetyUiState())
    val ui: StateFlow<SafetyUiState> = _ui.asStateFlow()

    fun openReport(target: ReportTarget, targetId: Long, title: String) =
        _ui.update { it.copy(request = SafetyRequest.Report(target, targetId, title), reason = null, detail = "") }

    fun openBlock(userId: Long, name: String) = _ui.update { it.copy(request = SafetyRequest.Block(userId, name)) }
    fun chooseReason(reason: ReportReason) = _ui.update { it.copy(reason = reason) }
    fun editDetail(text: String) = _ui.update { it.copy(detail = text.take(REPORT_DETAIL_MAX)) }
    fun dismiss() = _ui.update { if (it.sending) it else it.copy(request = null) }
    fun consumeMessage() = _ui.update { it.copy(message = null) }
    fun consumeDone() = _ui.update { it.copy(done = null) }

    fun confirm() {
        val s = _ui.value
        if (s.sending) return
        when (val r = s.request ?: return) {
            is SafetyRequest.Report -> {
                // 신고 처리 결과는 앱에 오지 않으므로 접수됐다고만 알린다(api.md 13.1).
                val reason = s.reason ?: return
                send(AppText.get(R.string.safety_msg_reported), SafetyDone.Reported(r.target, r.targetId), changesLists = r.target == ReportTarget.PROOF) {
                    safety.report(r.target, r.targetId, reason, s.detail)
                }
            }
            is SafetyRequest.Block -> send(AppText.get(R.string.safety_msg_blocked_fmt, r.name), SafetyDone.Blocked(r.userId), changesLists = true) { safety.block(r.userId) }
        }
    }

    private fun send(done: String, result: SafetyDone, changesLists: Boolean, request: suspend () -> ApiResult<Unit>) {
        _ui.update { it.copy(sending = true) }
        viewModelScope.launch {
            when (val r = request()) {
                is ApiResult.Success -> {
                    _ui.update { it.copy(sending = false, request = null, message = done, messageIsError = false, done = result) }
                    if (changesLists) onChanged()
                }
                is ApiResult.Failure -> _ui.update { it.copy(sending = false, message = SafetyErrorMessages.forApi(r.error), messageIsError = true) }
            }
        }
    }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            SafetyViewModel(container.userSafety) { container.proofSync.notifyChanged(refreshCoins = false) } as T
    }
}
