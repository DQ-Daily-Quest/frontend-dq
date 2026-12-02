package com.dailyquest.app.ui.decor

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.R
import com.dailyquest.app.data.auth.SessionState
import com.dailyquest.app.ui.auth.LocalAuth
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.avatar.rememberUserFaces
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.LocalDqToast
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.safety.ReportDialog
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
                        Btn("차단하기", Modifier.weight(1f).height(46.dp).testTag("userBlock"), style = BtnStyle.Danger, size = 14f, onClick = vm::openBlock)
                    }
                }
            }
        }
    }

    when (ui.dialog) {
        SafetyDialog.REPORT -> ReportDialog(
            title = "${name}님을 신고할까요?", reason = ui.reason, detail = ui.detail, sending = ui.sending,
            onChoose = vm::chooseReason, onDetail = vm::editDetail, onConfirm = vm::confirmReport, onDismiss = vm::dismiss,
        )
        SafetyDialog.BLOCK -> DqConfirmDialog(
            title = "${name}님을 차단할까요?",
            // 차단해도 바뀌는 것(api.md 13.2): 내 피드·승인 대기에서 상대 인증이 빠지고 알림이 오지 않는다. 상대에게 알리지 않는다.
            body = "${name}님의 인증이 내 피드와 승인 대기에 보이지 않고, 인증 알림도 오지 않아요. 상대에게는 알리지 않아요.",
            confirmLabel = "차단하기", danger = true, icon = R.drawable.ic_close,
            confirmTag = "userBlockConfirm", cancelTag = "userBlockCancel", confirmEnabled = !ui.sending,
            onConfirm = vm::confirmBlock, onDismiss = vm::dismiss,
        )
        null -> Unit
    }
}
