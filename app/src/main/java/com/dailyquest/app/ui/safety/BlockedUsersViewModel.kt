package com.dailyquest.app.ui.safety

import com.dailyquest.app.R
import com.dailyquest.app.data.settings.AppText
import androidx.lifecycle.ViewModel
import androidx.lifecycle.ViewModelProvider
import androidx.lifecycle.viewModelScope
import com.dailyquest.app.data.auth.AppContainer
import com.dailyquest.app.data.remote.ApiResult
import com.dailyquest.app.data.safety.BlockedUser
import com.dailyquest.app.data.safety.SafetyErrorMessages
import com.dailyquest.app.data.safety.UserSafety
import kotlinx.coroutines.flow.MutableStateFlow
import kotlinx.coroutines.flow.StateFlow
import kotlinx.coroutines.flow.asStateFlow
import kotlinx.coroutines.flow.update
import kotlinx.coroutines.launch

data class BlockedUsersUiState(
    val loading: Boolean = false,
    val loaded: Boolean = false,
    /** 목록을 못 받았을 때. */
    val error: String? = null,
    /** 최근에 차단한 순서(서버 순서 그대로). */
    val items: List<BlockedUser> = emptyList(),
    /** 차단을 푸는 중인 사람. 그 줄의 버튼을 막는다. */
    val unblocking: Set<Long> = emptySet(),
    /** 한 번 보여 줄 안내. 보여 준 뒤 [BlockedUsersViewModel.consumeMessage]로 지운다. */
    val message: String? = null,
    val messageIsError: Boolean = false,
)

/**
 * 마이 화면 "차단 관리" (사용자 신고·차단 S-4, api.md 13.2·13.3). 차단한 사람 목록과 차단 풀기.
 * 차단을 풀면 그 사람의 인증이 내 피드·승인 대기에 다시 보이므로 [onChanged]로 목록을 다시 받게 한다.
 */
class BlockedUsersViewModel(
    private val safety: UserSafety,
    private val onChanged: () -> Unit = {},
) : ViewModel() {
    private val _ui = MutableStateFlow(BlockedUsersUiState())
    val ui: StateFlow<BlockedUsersUiState> = _ui.asStateFlow()

    fun load() {
        if (_ui.value.loading) return
        _ui.update { it.copy(loading = true, error = null) }
        viewModelScope.launch {
            when (val r = safety.blocks()) {
                is ApiResult.Success -> _ui.update { it.copy(loading = false, loaded = true, items = r.value) }
                is ApiResult.Failure -> _ui.update { it.copy(loading = false, error = SafetyErrorMessages.forApi(r.error)) }
            }
        }
    }

    fun unblock(user: BlockedUser) {
        if (user.userId in _ui.value.unblocking) return
        _ui.update { it.copy(unblocking = it.unblocking + user.userId) }
        viewModelScope.launch {
            when (val r = safety.unblock(user.userId)) {
                is ApiResult.Success -> {
                    _ui.update {
                        it.copy(
                            items = it.items.filterNot { u -> u.userId == user.userId }, unblocking = it.unblocking - user.userId,
                            message = AppText.get(R.string.safety_msg_unblocked_fmt, user.nickname), messageIsError = false,
                        )
                    }
                    onChanged()
                }
                is ApiResult.Failure -> _ui.update {
                    it.copy(unblocking = it.unblocking - user.userId, message = SafetyErrorMessages.forApi(r.error), messageIsError = true)
                }
            }
        }
    }

    fun consumeMessage() = _ui.update { it.copy(message = null) }

    class Factory(private val container: AppContainer) : ViewModelProvider.Factory {
        @Suppress("UNCHECKED_CAST")
        override fun <T : ViewModel> create(modelClass: Class<T>): T =
            BlockedUsersViewModel(container.userSafety) { container.proofSync.notifyChanged(refreshCoins = false) } as T
    }
}
