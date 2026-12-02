package com.dailyquest.app.ui.safety

import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.runtime.rememberUpdatedState
import androidx.compose.ui.res.stringResource
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.R
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.LocalDqToast
import com.dailyquest.app.ui.room.LocalAppContainer

/**
 * 화면 하나의 신고·차단. 창([SafetyDialogs])과 알림을 함께 그리고, 서버가 받아 주면 [onDone]을 한 번 부른다.
 * [key]는 화면마다 다르게(같은 화면을 여러 번 열어도 상태가 섞이지 않게).
 */
@Composable
fun rememberSafety(key: String, onDone: (SafetyDone) -> Unit = {}): SafetyViewModel {
    val vm: SafetyViewModel = viewModel(key = "safety-$key", factory = SafetyViewModel.Factory(LocalAppContainer.current))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val toast = LocalDqToast.current
    val latestOnDone by rememberUpdatedState(onDone)
    LaunchedEffect(ui.message) { ui.message?.let { toast.show(it, isError = ui.messageIsError); vm.consumeMessage() } }
    LaunchedEffect(ui.done) { ui.done?.let { vm.consumeDone(); latestOnDone(it) } }
    SafetyDialogs(vm)
    return vm
}

/** 열린 신고·차단 창. */
@Composable
fun SafetyDialogs(vm: SafetyViewModel) {
    val ui by vm.ui.collectAsStateWithLifecycle()
    when (val r = ui.request) {
        is SafetyRequest.Report -> ReportDialog(
            title = r.title, reason = ui.reason, detail = ui.detail, sending = ui.sending,
            onChoose = vm::chooseReason, onDetail = vm::editDetail, onConfirm = vm::confirm, onDismiss = vm::dismiss,
        )
        is SafetyRequest.Block -> DqConfirmDialog(
            title = stringResource(R.string.safety_block_confirm_title_fmt, r.name),
            // 차단해도 바뀌는 것(api.md 13.2): 내 피드·승인 대기에서 상대 인증이 빠지고 알림이 오지 않는다. 상대에게 알리지 않는다.
            body = stringResource(R.string.safety_block_confirm_body_fmt, r.name),
            confirmLabel = stringResource(R.string.safety_block_action), danger = true, icon = R.drawable.ic_close,
            confirmTag = "blockConfirm", cancelTag = "blockCancel", confirmEnabled = !ui.sending,
            onConfirm = vm::confirm, onDismiss = vm::dismiss,
        )
        null -> Unit
    }
}
