package com.dailyquest.app.ui.proof

import android.content.ActivityNotFoundException
import android.content.Intent
import android.net.Uri
import androidx.compose.foundation.background
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.material3.AlertDialog
import androidx.compose.material3.Text
import androidx.compose.material3.TextButton
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.remember
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.data.mission.MissionType
import com.dailyquest.app.data.proof.ProofDetail
import com.dailyquest.app.data.proof.ProofMediaType
import com.dailyquest.app.data.proof.ProofStatus
import com.dailyquest.app.data.proof.Reaction
import androidx.compose.foundation.clickable
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.semantics.semantics
import androidx.compose.ui.semantics.stateDescription
import com.dailyquest.app.data.proof.VoteChoice
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.backOrHome
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.FieldLabel
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.DqConfirmDialog
import com.dailyquest.app.ui.avatar.rememberUserFaces
import com.dailyquest.app.ui.avatar.ProfileFace
import androidx.compose.foundation.Image
import androidx.compose.foundation.layout.size
import androidx.compose.ui.res.painterResource
import com.dailyquest.app.R
import com.dailyquest.app.ui.i18n.localizedKstDateTime
import com.dailyquest.app.ui.i18n.localizedLabel
import com.dailyquest.app.ui.components.DqNoticeChip
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.data.safety.ReportTarget
import com.dailyquest.app.ui.safety.rememberSafety
import com.dailyquest.app.ui.theme.DQColors
import com.dailyquest.app.ui.proof.DELETE_OUTCOME_UNKNOWN_MESSAGE
import com.dailyquest.app.ui.proof.PROOF_NOTICE_APPROVED_PREFIX
import com.dailyquest.app.ui.proof.PROOF_NOT_FOUND_MESSAGE
import com.dailyquest.app.ui.proof.PROOF_NOTICE_REJECTED
import com.dailyquest.app.ui.proof.PROOF_NOTICE_VOTED_PREFIX
import com.dailyquest.app.ui.proof.REACTION_OUTCOME_UNKNOWN_MESSAGE
import com.dailyquest.app.ui.proof.VOTE_OUTCOME_UNKNOWN_MESSAGE

/** 인증 상세 — 서버 GET /proofs/{id}가 주는 정보만 표시하고, 승인·거절 버튼은 서버가 허용할 때만 보인다. */
@Composable
fun ProofDetailScreen(viewModel: ProofDetailViewModel) {
    val nav = LocalNav.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    val d = ui.detail
    var confirm by remember { mutableStateOf<VoteChoice?>(null) }
    var confirmDelete by remember { mutableStateOf(false) }
    androidx.compose.runtime.LaunchedEffect(ui.deleted) { if (ui.deleted) nav.backOrHome() }
    // 승인/거절이 서버에서 확정되면 결과를 안내하고 이전 목록(대기 목록, 피드, 미션 등)으로 돌아간다.
    // 상세 화면은 백스택에서 빠지므로 뒤로가기에서 처리 전 상태가 다시 보이지 않는다.
    val toast = com.dailyquest.app.ui.components.LocalDqToast.current
    // 뷰모델은 코드값을 넘긴다. 알림에도 화면과 같은 문구로 바꿔 띄운다.
    val voteNotice = ui.voteNotice?.let { localizeProofDetailMessage(it) }
    androidx.compose.runtime.LaunchedEffect(ui.voteCompleted) {
        if (!ui.voteCompleted) return@LaunchedEffect
        voteNotice?.let { toast.show(it) }
        viewModel.consumeVoteCompleted()
        nav.backOrHome()
    }
    val proofNotFoundNotice = stringResource(R.string.proof_not_found_notice)
    androidx.compose.runtime.LaunchedEffect(ui.proofNotFound) {
        if (!ui.proofNotFound) return@LaunchedEffect
        toast.show(proofNotFoundNotice, isError = true)
        viewModel.consumeProofNotFound()
        nav.backOrHome()
    }
    // 신고·차단(api.md 13장). 신고한 인증과 차단한 사람의 인증은 내 피드·승인 대기에서 빠지므로 이전 목록으로 돌아간다(목록은 다시 받는다).
    val safety = d?.let { rememberSafety("proof-${it.proof.proofId}") { nav.backOrHome() } }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("proofDetail")) {
            NavHeader(stringResource(R.string.proof_detail_title), divider = true)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp)) {
                when {
                    d == null && ui.error == null -> Txt(stringResource(R.string.proof_loading), size = 13f, color = DQColors.Muted)
                    d == null -> {
                        Txt(ui.error.orEmpty(), size = 13f, color = DQColors.Orange, modifier = Modifier.testTag("proofDetailError"))
                        if (!ui.gone) Btn(stringResource(R.string.common_retry), Modifier.padding(top = 16.dp).width(140.dp).height(44.dp)) { viewModel.retry() }
                        Btn(stringResource(R.string.proof_back), Modifier.padding(top = 10.dp).width(140.dp).height(44.dp)) { nav.backOrHome() }
                    }
                    else -> {
                        Body(d, ui.userId, ui.error)
                        ReactionBar(d.reactions, enabled = !ui.reacting && !ui.deleting) { viewModel.toggleReaction(it) }
                        ui.reactionError?.let { Txt(localizeProofDetailMessage(it), size = 12f, color = DQColors.Orange, modifier = Modifier.padding(top = 8.dp).testTag("reactionError")) }
                        if (ui.canDelete) Btn(stringResource(R.string.proof_delete_action), Modifier.padding(top = 14.dp).fillMaxWidth().height(44.dp).testTag("proofDelete"), BtnStyle.Outline, size = 13f) { confirmDelete = true }
                        ui.deleteError?.let { Txt(localizeProofDetailMessage(it), size = 12f, color = DQColors.Orange, modifier = Modifier.padding(top = 8.dp).testTag("proofDeleteError")) }
                    }
                }
                ui.voteNotice?.let {
                    Txt(localizeProofDetailMessage(it), size = 13f, weight = Bold, color = DQColors.PrimaryStrong, modifier = Modifier.padding(top = 14.dp).testTag("proofVoteNotice"))
                }
                ui.voteError?.let {
                    Txt(localizeProofDetailMessage(it), size = 12.5f, color = DQColors.Orange, modifier = Modifier.padding(top = 14.dp).testTag("proofVoteError"))
                }
                if (d != null && ui.canVote) {
                    Row(Modifier.padding(top = 18.dp), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn(stringResource(R.string.proof_vote_reject), Modifier.weight(1f).height(50.dp).testTag("proofReject"), BtnStyle.Outline, enabled = !ui.voting) { confirm = VoteChoice.REJECT }
                        Btn(stringResource(R.string.proof_vote_approve), Modifier.weight(1f).height(50.dp).testTag("proofApprove"), enabled = !ui.voting) { confirm = VoteChoice.APPROVE }
                    }
                } else if (d != null && ui.voting) {
                    Txt(stringResource(R.string.common_processing), size = 12.5f, color = DQColors.Muted, modifier = Modifier.padding(top = 14.dp))
                }
                // 다른 사람 인증: 이 인증 신고, 올린 사람 차단. 내 인증에는 두지 않는다(서버도 409).
                if (d != null && safety != null && !d.isMine(ui.userId)) {
                    val author = d.proof.user
                    val reportTitle = stringResource(R.string.safety_report_proof_confirm_title)
                    Row(Modifier.padding(top = 22.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                        Btn(stringResource(R.string.safety_report_action), Modifier.weight(1f).height(44.dp).testTag("proofReport"), BtnStyle.Report, size = 13f) {
                            safety.openReport(ReportTarget.PROOF, d.proof.proofId, reportTitle)
                        }
                        Btn(stringResource(R.string.safety_block_action), Modifier.weight(1f).height(44.dp).testTag("proofBlockAuthor"), BtnStyle.Danger, size = 13f) {
                            safety.openBlock(author.userId, author.nickname)
                        }
                    }
                }
            }
        }
    }

    if (confirmDelete && d != null) {
        // 인증 삭제 확인(QA 디자인): 인증 카드(사진·미션·승인 대기), 복구 불가 안내.
        DqConfirmDialog(
            title = stringResource(R.string.proof_delete_confirm_title),
            body = stringResource(R.string.proof_delete_confirm_body),
            confirmLabel = stringResource(R.string.proof_delete_confirm_action), danger = true, icon = R.drawable.ic_delete, confirmTag = "proofDeleteConfirm",
            onConfirm = { confirmDelete = false; viewModel.requestDelete() }, onDismiss = { confirmDelete = false },
            content = {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DQColors.Soft).padding(10.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProofMediaThumb(
                        d.proof.mediaType, d.proof.mediaUrl, d.proof.thumbnailUrl,
                        Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(DQColors.White),
                    )
                    Column(Modifier.weight(1f)) {
                        Txt(d.missionContent, size = 15f, weight = Bold, maxLines = 2)
                        Box(Modifier.padding(top = 4.dp).clip(RoundedCornerShape(8.dp)).background(DQColors.Gold.copy(alpha = 0.14f)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                            Txt(stringResource(R.string.proof_status_pending), size = 11.5f, weight = Bold, color = DQColors.Gold)
                        }
                    }
                }
            },
            footer = {
                Txt(stringResource(R.string.proof_delete_irreversible_notice), size = 14f, weight = Bold, color = DQColors.Danger, modifier = Modifier.padding(bottom = 10.dp))
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(12.dp)).background(DQColors.Bg).padding(vertical = 10.dp, horizontal = 12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp, Alignment.CenterHorizontally),
                ) {
                    Image(painterResource(R.drawable.ic_info), null, Modifier.size(16.dp))
                    Txt(stringResource(R.string.proof_delete_only_pending_notice), size = 12.5f, color = DQColors.Muted)
                }
            },
        )
    }

    val pick = confirm
    if (pick != null && d != null) {
        val approve = pick == VoteChoice.APPROVE
        // 승인·거절 확인(QA 디자인): 인증 카드(사진·영상 첫 장면, 제출자·미션), 보상/재인증 안내.
        DqConfirmDialog(
            title = if (approve) stringResource(R.string.proof_vote_confirm_approve_title) else stringResource(R.string.proof_vote_confirm_reject_title),
            body = if (approve) stringResource(R.string.proof_vote_confirm_approve_body) else stringResource(R.string.proof_vote_confirm_reject_body),
            confirmLabel = if (approve) stringResource(R.string.proof_vote_approve) else stringResource(R.string.proof_vote_reject),
            danger = !approve,
            confirmTag = "proofVoteConfirm",
            onConfirm = { confirm = null; if (approve) viewModel.approve() else viewModel.reject() },
            onDismiss = { confirm = null },
            content = {
                Row(
                    Modifier.fillMaxWidth().clip(RoundedCornerShape(14.dp)).background(DQColors.Soft).padding(12.dp),
                    verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(12.dp),
                ) {
                    ProofMediaThumb(
                        d.proof.mediaType, d.proof.mediaUrl, d.proof.thumbnailUrl,
                        Modifier.size(56.dp).clip(RoundedCornerShape(10.dp)).background(DQColors.White),
                    )
                    Column(Modifier.weight(1f)) {
                        Txt(d.proof.user.nickname, size = 15f, weight = Bold, maxLines = 1)
                        Txt(d.missionContent, size = 13f, color = DQColors.Muted, maxLines = 1)
                    }
                }
            },
            footer = {
                if (approve) DqNoticeChip(R.drawable.ic_gift, stringResource(R.string.proof_vote_approve_notice), DQColors.InkGreen)
                else DqNoticeChip(R.drawable.ic_refresh, stringResource(R.string.proof_vote_reject_notice), DQColors.Danger)
            },
        )
    }
}

@Composable
private fun localizeProofDetailMessage(message: String): String {
    fun parseInts(parts: List<String>): List<Int>? {
        val out = mutableListOf<Int>()
        for (i in parts.indices) out += parts[i].toIntOrNull() ?: return null
        return out
    }

    return when {
        message == REACTION_OUTCOME_UNKNOWN_MESSAGE -> stringResource(R.string.proof_reaction_outcome_unknown)
        message == DELETE_OUTCOME_UNKNOWN_MESSAGE -> stringResource(R.string.proof_delete_outcome_unknown)
        message == VOTE_OUTCOME_UNKNOWN_MESSAGE -> stringResource(R.string.proof_vote_outcome_unknown)
        message == PROOF_NOT_FOUND_MESSAGE -> stringResource(R.string.proof_not_found_notice)
        message == PROOF_NOTICE_REJECTED -> stringResource(R.string.proof_vote_notice_rejected)
        message.startsWith(PROOF_NOTICE_VOTED_PREFIX) -> {
            val payload = message.removePrefix(PROOF_NOTICE_VOTED_PREFIX).split(':')
            val nums = parseInts(payload) ?: return message
            stringResource(R.string.proof_vote_notice_voted_fmt, nums[0], nums[1], nums[2])
        }
        message.startsWith(PROOF_NOTICE_APPROVED_PREFIX) -> {
            val payload = message.removePrefix(PROOF_NOTICE_APPROVED_PREFIX).split(':')
            if (payload.size < 3) return message
            val who = payload[0]
            val reward = payload[1].toIntOrNull()
            val streak = payload[2].toIntOrNull() ?: 0
            val approved = stringResource(R.string.proof_vote_notice_approved)
            if (reward == null) {
                approved
            } else {
                val whoText = if (who.isBlank()) "" else stringResource(R.string.room_member_name_fmt, who)
                val streakText = if (streak > 0) stringResource(R.string.mission_streak_bonus_fmt, streak) else ""
                val rewardText = stringResource(R.string.proof_vote_notice_approved_reward_fmt, whoText, reward, streakText)
                "$approved $rewardText".trim()
            }
        }
        else -> message
    }
}

@Composable
private fun Body(d: ProofDetail, myUserId: Long?, error: String?) {
    val p = d.proof
    val missionTypeLabel = if (d.missionType == MissionType.APP) {
        stringResource(R.string.proof_mission_type_app)
    } else {
        stringResource(R.string.proof_mission_type_member)
    }
    Txt(stringResource(R.string.proof_room_type_fmt, d.roomName, missionTypeLabel), size = 12f, color = DQColors.Muted)
    Txt(d.missionContent, size = 18f, weight = Bold, modifier = Modifier.padding(top = 6.dp))
    // 올린 사람: 프로필 얼굴 + 이름 + 시각(QA 디자인).
    val face = rememberUserFaces(listOf(p.user.userId))[p.user.userId]
    // 누르면 그 사람 방(개인 방 P-3).
    val nav = com.dailyquest.app.navigation.LocalNav.current
    Row(
        Modifier.padding(top = 10.dp)
            .clickable(role = androidx.compose.ui.semantics.Role.Button) { nav.navigate(com.dailyquest.app.navigation.Routes.userRoom(p.user.userId, p.user.nickname)) }
            .testTag("proofAuthor"),
        verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(10.dp),
    ) {
        ProfileFace(face, 40.dp, contentDescription = stringResource(R.string.proof_author_avatar_desc_fmt, p.user.nickname))
        Column {
            Txt(
                if (d.isMine(myUserId)) stringResource(R.string.proof_author_me_fmt, p.user.nickname) else p.user.nickname,
                size = 14.5f,
                weight = Bold,
                maxLines = 1,
            )
            p.createdAtMs?.let { Txt(localizedKstDateTime(it), size = 12f, color = DQColors.Muted) }
        }
    }

    when (p.mediaType) {
        ProofMediaType.TEXT -> Unit
        ProofMediaType.IMAGE -> RemoteImage(
            p.mediaUrl, Modifier.padding(top = 14.dp).fillMaxWidth().height(300.dp).clip(RoundedCornerShape(20.dp)).background(DQColors.Soft).testTag("proofImage"),
        )
        ProofMediaType.VIDEO -> VideoProofView(
            p.mediaUrl, Modifier.padding(top = 14.dp).fillMaxWidth().height(300.dp).clip(RoundedCornerShape(20.dp)),
            fallbackThumbUrl = p.thumbnailUrl, tag = "proofVideo",
        )
    }
    if (!p.text.isNullOrBlank()) {
        DqCard(Modifier.padding(top = 12.dp).fillMaxWidth(), radius = 14.dp, soft = true) {
            Txt(p.text, size = 13.5f, modifier = Modifier.padding(12.dp).testTag("proofText"))
        }
    }

    DqCard(Modifier.padding(top = 14.dp).fillMaxWidth(), radius = 16.dp, soft = true) {
        Column(Modifier.padding(14.dp), verticalArrangement = Arrangement.spacedBy(6.dp)) {
            if (d.isAutoApproved) {
                Txt(stringResource(R.string.proof_auto_approved_title), size = 14f, weight = Bold, modifier = Modifier.testTag("proofStatus"))
                Txt(stringResource(R.string.proof_auto_approved_body), size = 12.5f, modifier = Modifier.testTag("proofAutoApproved"))
            } else {
                Txt(p.status.localizedLabel(), size = 14f, weight = Bold, modifier = Modifier.testTag("proofStatus"))
                // 필요 승인 수는 아직 투표가 진행 중일 때만 의미가 있어, 확정된 인증에서는 생략한다.
                val needed = if (p.status == ProofStatus.PENDING) {
                    stringResource(R.string.proof_vote_counts_needed_fmt, p.approval.required)
                } else {
                    ""
                }
                Txt(
                    stringResource(R.string.proof_vote_counts_fmt, p.approval.approved, p.approval.rejected, needed),
                    size = 12.5f,
                    modifier = Modifier.testTag("proofCounts"),
                )
            }
            p.approval.myVote?.let {
                val voteLabel = if (it == VoteChoice.APPROVE) stringResource(R.string.proof_vote_choice_approve) else stringResource(R.string.proof_vote_choice_reject)
                Txt(stringResource(R.string.proof_my_vote_fmt, voteLabel), size = 12.5f, color = DQColors.Muted, modifier = Modifier.testTag("proofMyVote"))
            }
            if (p.status == ProofStatus.REJECTED && d.isMine(myUserId)) Txt(stringResource(R.string.proof_rejected_resubmit_hint), size = 12f, color = DQColors.Muted)
        }
    }
    if (p.approval.voters.isNotEmpty()) {
        FieldLabel(stringResource(R.string.proof_vote_status_section))
        p.approval.voters.forEach {
            val voteLabel = when (it.vote) {
                VoteChoice.APPROVE -> stringResource(R.string.proof_vote_choice_approve)
                VoteChoice.REJECT -> stringResource(R.string.proof_vote_choice_reject)
                null -> stringResource(R.string.proof_vote_choice_pending)
            }
            Txt(stringResource(R.string.proof_vote_status_line_fmt, it.nickname, voteLabel), size = 12.5f, modifier = Modifier.padding(start = 4.dp, bottom = 4.dp))
        }
    }
    if (error != null) Txt(error, size = 11.5f, color = DQColors.Orange, modifier = Modifier.padding(top = 10.dp))
}

@Composable
private fun ReactionBar(reactions: List<Reaction>, enabled: Boolean, onToggle: (String) -> Unit) {
    FieldLabel(stringResource(R.string.proof_reaction_label))
    val selectedState = stringResource(R.string.proof_reaction_selected)
    val notSelectedState = stringResource(R.string.proof_reaction_not_selected)
    Row(Modifier.fillMaxWidth().testTag("reactionBar"), horizontalArrangement = Arrangement.spacedBy(6.dp)) {
        reactions.forEach { r ->
            val bg = if (r.reacted) DQColors.PrimaryStrong.copy(alpha = 0.18f) else DQColors.Soft
            Row(
                Modifier.weight(1f).clip(RoundedCornerShape(14.dp)).background(bg)
                    .clickable(enabled = enabled, role = Role.Button) { onToggle(r.emoji) }
                    .semantics { stateDescription = if (r.reacted) selectedState else notSelectedState }
                    .padding(vertical = 8.dp).testTag("reaction-${r.emoji}"),
                horizontalArrangement = Arrangement.Center, verticalAlignment = Alignment.CenterVertically,
            ) {
                Txt("${r.emoji} ${r.count}", size = 13f, weight = if (r.reacted) Bold else com.dailyquest.app.ui.components.Medium)
            }
        }
    }
}
