package com.dailyquest.app.ui.decor

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.R
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.ui.auth.LocalAuth
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.avatar.rememberUserFaces
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.DqDialogButton
import com.dailyquest.app.ui.components.DqIconBadge
import com.dailyquest.app.ui.components.DqPopup
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.LocalDqToast
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors

/**
 * 다른 사람 방 보기 (개인 방 P-3). 방 화면의 멤버 얼굴, 인증 상세의 작성자를 누르면 연다.
 * 그 사람 얼굴·이름과 3D 방을 보여 준다. 보기만 하고(꾸미기 버튼 없음), 방을 누르면 크게 보기.
 * 방 아래에 "신고하기"·"차단하기"(사용자 신고·차단 1단계). 내 방이면 두지 않는다.
 */
@Composable
fun UserRoomScreen(userId: Long, name: String) {
    val nav = LocalNav.current
    val face = rememberUserFaces(listOf(userId))[userId]
    val session by LocalAuth.current.session.collectAsStateWithLifecycle()
    val isMe = (session as? SessionState.Authenticated)?.profile?.userId == userId
    val safety = LocalAppContainer.current.userSafety
    val vm: UserSafetyViewModel = viewModel(key = "userSafety-$userId", factory = UserSafetyViewModel.Factory(userId, name, safety))
    val ui by vm.ui.collectAsStateWithLifecycle()
    val toast = LocalDqToast.current

    LaunchedEffect(ui.message) {
        ui.message?.let { toast.show(it, isError = ui.messageIsError); vm.consumeMessage() }
    }
    // 차단했으면 그 사람 방에 머물지 않는다.
    LaunchedEffect(ui.blocked) { if (ui.blocked) nav.popBackStack() }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("userRoom")) {
            NavHeader("${name}님의 방", onBack = { nav.popBackStack() })
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 8.dp),
                verticalArrangement = Arrangement.spacedBy(14.dp),
            ) {
                Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp)) {
                    ProfileFace(face, 48.dp, contentDescription = "$name 아바타")
                    Txt(name, size = 18f, weight = Bold, maxLines = 1, modifier = Modifier.testTag("userRoomName"))
                }
                UserRoomCard(userId, Modifier.fillMaxWidth())
                Txt("방을 누르면 크게 볼 수 있어요.", size = 12f, color = DQColors.Muted)
                if (!isMe) {
                    Row(Modifier.fillMaxWidth().padding(top = 6.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn("신고하기", Modifier.weight(1f).height(46.dp).testTag("userReport"), style = BtnStyle.Outline, size = 14f, onClick = vm::openReport)
                        Btn("차단하기", Modifier.weight(1f).height(46.dp).testTag("userBlock"), style = BtnStyle.Outline, size = 14f, onClick = vm::openBlock)
                    }
                }
            }
        }
    }

    when (ui.dialog) {
        SafetyDialog.REPORT -> ReportDialog(
            name = name, reason = ui.reason, sending = ui.sending,
            onChoose = vm::chooseReason, onConfirm = vm::confirmReport, onDismiss = vm::dismiss,
        )
        SafetyDialog.BLOCK -> DqConfirmDialog(
            title = "${name}님을 차단할까요?",
            confirmLabel = "차단하기", danger = true, icon = R.drawable.ic_close,
            confirmTag = "userBlockConfirm", cancelTag = "userBlockCancel", confirmEnabled = !ui.sending,
            onConfirm = vm::confirmBlock, onDismiss = vm::dismiss,
        )
        null -> Unit
    }
}

/** 신고 창: 사유 하나를 고르면 "신고하기"를 누를 수 있다. */
@Composable
private fun ReportDialog(
    name: String,
    reason: ReportReason?,
    sending: Boolean,
    onChoose: (ReportReason) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DqPopup(onDismiss, tag = "userReportDialog") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            DqIconBadge(R.drawable.ic_close, DQColors.Danger)
            Txt("${name}님을 신고할까요?", size = 19f, weight = Bold, color = DQColors.InkGreen, align = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            Txt("신고 사유를 골라 주세요.", size = 14f, color = DQColors.Ink, modifier = Modifier.padding(top = 6.dp))
            Column(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportReason.entries.forEach { r -> ReasonRow(r, selected = r == reason) { onChoose(r) } }
            }
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DqDialogButton("취소", Modifier.weight(1f).testTag("userReportCancel"), filled = false, onClick = onDismiss)
                DqDialogButton(
                    "신고하기", Modifier.weight(1f).testTag("userReportConfirm"),
                    color = DQColors.Danger, enabled = reason != null && !sending, onClick = onConfirm,
                )
            }
        }
    }
}

@Composable
private fun ReasonRow(reason: ReportReason, selected: Boolean, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape)
            .background(if (selected) DQColors.Soft else DQColors.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) DQColors.InkGreen else DQColors.Line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 14.dp, vertical = 12.dp)
            .testTag("reportReason_${reason.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        Box(
            Modifier.size(18.dp).clip(CircleShape).border(2.dp, if (selected) DQColors.InkGreen else DQColors.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(9.dp).clip(CircleShape).background(DQColors.InkGreen))
        }
        Txt(reason.label, size = 14.5f, weight = if (selected) Bold else androidx.compose.ui.text.font.FontWeight.Normal, color = DQColors.Ink)
    }
}
