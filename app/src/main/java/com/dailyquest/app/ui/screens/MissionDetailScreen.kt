package com.dailyquest.app.ui.screens

import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.foundation.layout.Box
import androidx.compose.material3.DropdownMenu
import androidx.compose.material3.DropdownMenuItem
import androidx.compose.material3.Text
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.semantics.Role
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.MissionDetail
import com.dailyquest.app.data.mission.MissionState
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.navigation.backOrHome
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.FieldLabel
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.i18n.proofStatusLabel
import com.dailyquest.app.ui.mission.MissionDetailViewModel
import com.dailyquest.app.ui.mission.MISSION_DELETE_OUTCOME_UNKNOWN
import com.dailyquest.app.ui.theme.DQColors

/**
 * 미션 상세 — 서버 GET /missions/{id}. 수행 가능한 미션이면 인증하기, 이미 낸 인증이 있으면 내 인증 보기로 이어진다.
 * 인증 가능 여부의 최종 판단은 서버(제출 API)가 한다.
 */
@Composable
fun MissionDetailScreen(roomId: Long, viewModel: MissionDetailViewModel) {
    val nav = LocalNav.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val detail = ui.detail
    val now = rememberNowMs(detail)
    var menuOpen by remember { mutableStateOf(false) }
    var confirmDelete by remember { mutableStateOf(false) }

    // 삭제 성공 이벤트는 한 번만 처리한다. 이동 후 비우고 이 화면은 back stack에서 제거된다.
    LaunchedEffect(ui.deleted) {
        if (!ui.deleted) return@LaunchedEffect
        viewModel.consumeDeleted()
        nav.backOrHome()
    }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("missionDetail")) {
            NavHeader(stringResource(R.string.mission_detail_title), divider = true, right = if (ui.showMenu) {
                {
                    Box {
                        Txt(
                            "⋯", size = 24f, weight = Bold,
                            modifier = Modifier.clickable(role = Role.Button) { menuOpen = true }.padding(horizontal = 8.dp).testTag("missionMenu"),
                        )
                        DropdownMenu(expanded = menuOpen, onDismissRequest = { menuOpen = false }) {
                            if (ui.canEdit) DropdownMenuItem(
                                text = { Text(stringResource(R.string.mission_menu_edit)) },
                                onClick = { menuOpen = false; nav.navigate(Routes.missionEdit(ui.missionId, roomId)) },
                                modifier = Modifier.testTag("missionMenuEdit"),
                            )
                            if (ui.canDelete) DropdownMenuItem(
                                text = { Text(stringResource(R.string.mission_menu_delete)) },
                                onClick = { menuOpen = false; confirmDelete = true },
                                modifier = Modifier.testTag("missionMenuDelete"),
                            )
                        }
                    }
                }
            } else null)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                when {
                    detail == null && ui.error == null -> Txt(stringResource(R.string.mission_loading), size = 13f, color = DQColors.Muted)
                    detail == null -> {
                        Txt(ui.error.orEmpty(), size = 13f, color = DQColors.Orange, modifier = Modifier.testTag("missionDetailError"))
                        if (!ui.gone) Btn(stringResource(R.string.common_retry), Modifier.padding(top = 16.dp).width(140.dp).height(44.dp)) { viewModel.retry() }
                        Btn(stringResource(R.string.mission_detail_back), Modifier.padding(top = 10.dp).width(140.dp).height(44.dp)) { nav.backOrHome() }
                    }
                    else -> DetailBody(detail, roomId, ui.userId, now, ui.error)
                }
                ui.actionError?.let {
                    Txt(localizeMissionActionError(it), size = 12f, color = DQColors.Orange, modifier = Modifier.padding(top = 10.dp).testTag("missionActionError"))
                }
            }
        }
    }

    if (confirmDelete) {
        // 앱 확인 창(QA 디자인): 인증 삭제와 같은 빨간 휴지통.
        DqConfirmDialog(
            title = stringResource(R.string.mission_delete_confirm_title),
            body = stringResource(R.string.mission_delete_confirm_body),
            confirmLabel = stringResource(R.string.mission_delete_confirm_action), danger = true, icon = R.drawable.ic_delete,
            confirmTag = "missionDeleteConfirm", cancelTag = "missionDeleteCancel", confirmEnabled = !ui.deleting,
            onConfirm = { confirmDelete = false; viewModel.delete() }, onDismiss = { confirmDelete = false },
        )
    }
}

@Composable
private fun localizeMissionActionError(message: String): String = when (message) {
    MISSION_DELETE_OUTCOME_UNKNOWN -> stringResource(R.string.mission_delete_outcome_unknown)
    else -> message
}

@Composable
private fun DetailBody(d: MissionDetail, routeRoomId: Long, myUserId: Long?, now: Long, error: String?) {
    val nav = LocalNav.current
    val m = d.mission
    val state = m.state(myUserId, now, rejected = d.hasMyRejectedProof(myUserId))
    Txt(m.originLabel(myUserId), size = 12f, color = DQColors.Muted)
    Txt(m.content, size = 20f, weight = Bold, modifier = Modifier.padding(top = 6.dp))
    DqCard(Modifier.padding(top = 16.dp).fillMaxWidth(), radius = 16.dp, soft = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(8.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(4.dp)) {
                DqIcon(R.drawable.ic_coin_sm, 18.dp)
                Txt(stringResource(R.string.mission_reward_fmt, m.rewardCoins), size = 14f, weight = Bold)
                if (m.streakBonus > 0) Txt(stringResource(R.string.mission_streak_bonus_fmt, m.streakBonus), size = 12f, color = DQColors.Muted)
            }
            Txt(stringResource(R.string.mission_target_fmt, m.targetLabel()), size = 12.5f)
            Txt(m.dueLabel(now), size = 12.5f)
            Txt(stringResource(R.string.mission_my_state_fmt, state.label()), size = 12.5f, weight = Bold, modifier = Modifier.testTag("missionDetailState"))
            Txt(stringResource(R.string.mission_submitted_proofs_fmt, m.proofCount), size = 12.5f, color = DQColors.Muted)
        }
    }
    if (d.proofs.isNotEmpty()) {
        FieldLabel(stringResource(R.string.mission_proof_status_section))
        d.proofs.forEach {
            Txt(
                stringResource(R.string.mission_proof_user_status_fmt, it.user.nickname, proofStatusLabel(it.status)), size = 12.5f,
                modifier = Modifier.clickable { nav.navigate(Routes.proofDetail(it.proofId, m.roomId)) }.padding(start = 4.dp, bottom = 8.dp, top = 2.dp)
                    .testTag("missionProof-${it.proofId}"),
            )
        }
    }
    if (error != null) Txt(error, size = 11.5f, color = DQColors.Orange, modifier = Modifier.padding(top = 10.dp))
    when {
        state == MissionState.DOABLE || state == MissionState.RESUBMIT_NEEDED -> {
            val again = state == MissionState.RESUBMIT_NEEDED
            if (again) Txt(stringResource(R.string.mission_reproof_hint), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(top = 16.dp).testTag("missionReproofHint"))
            Btn(
                if (again) stringResource(R.string.mission_action_resubmit_proof) else stringResource(R.string.mission_action_submit_proof),
                Modifier.padding(top = 16.dp).fillMaxWidth().height(50.dp).testTag("missionProofAction"),
            ) {
                nav.navigate(Routes.proofSubmit(m.missionId, m.roomId))
            }
        }
        (state == MissionState.PENDING_REVIEW || state == MissionState.DONE) && m.myProofId != null ->
            Btn(stringResource(R.string.mission_action_view_my_proof), Modifier.padding(top = 16.dp).fillMaxWidth().height(50.dp).testTag("missionProofAction")) {
                nav.navigate(Routes.proofDetail(m.myProofId, m.roomId))
            }
    }
}
