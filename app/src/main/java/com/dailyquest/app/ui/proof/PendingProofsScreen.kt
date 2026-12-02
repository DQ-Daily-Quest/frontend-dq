package com.dailyquest.app.ui.proof

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.data.proof.PendingProof
import com.dailyquest.app.data.proof.ProofMediaType
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.navigation.backOrHome
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.i18n.localizedKstDateTime
import com.dailyquest.app.ui.theme.DQColors

/** 방의 승인 대기 인증 목록 — 서버가 "내가 아직 투표하지 않았고 승인할 수 있는" 인증만 내려준다. */
@Composable
fun PendingProofsScreen(roomId: Long, viewModel: PendingProofsViewModel) {
    val nav = LocalNav.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()
    DqScreen {
        Column(Modifier.fillMaxSize().testTag("pendingProofs")) {
            NavHeader(stringResource(R.string.pending_proofs_title), divider = true)
            Column(Modifier.fillMaxSize().verticalScroll(rememberScrollState()).padding(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                when {
                    ui.error != null -> {
                        Txt(ui.error.orEmpty(), size = 13f, color = DQColors.Orange, modifier = Modifier.testTag("pendingProofsError"))
                        if (!ui.gone) Btn(stringResource(R.string.common_retry), Modifier.width(140.dp).height(44.dp)) { viewModel.retry() }
                        else Btn(stringResource(R.string.proof_back), Modifier.width(140.dp).height(44.dp)) { nav.backOrHome() }
                    }
                    !ui.loaded -> Txt(stringResource(R.string.pending_proofs_loading), size = 13f, color = DQColors.Muted)
                    ui.items.isEmpty() -> Txt(stringResource(R.string.pending_proofs_empty), size = 13f, color = DQColors.Muted, modifier = Modifier.testTag("pendingProofsEmpty"))
                }
                ui.items.forEach { p -> PendingRow(p) { nav.navigate(Routes.proofDetail(p.proofId, roomId)) } }
                if (ui.hasNext) Btn(stringResource(R.string.common_view_more), Modifier.fillMaxWidth().height(40.dp), size = 13f, enabled = !ui.loadingMore) { viewModel.loadMore() }
            }
        }
    }
}

@Composable
private fun PendingRow(p: PendingProof, onClick: () -> Unit) {
    Row(
        Modifier.fillMaxWidth().clip(RoundedCornerShape(16.dp)).background(DQColors.Soft).clickable(onClick = onClick).padding(12.dp).testTag("pendingProof-${p.proofId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        if (p.mediaType == ProofMediaType.TEXT) {
            Txt(stringResource(R.string.proof_media_type_text), size = 14f, weight = Bold, modifier = Modifier.size(56.dp).padding(top = 16.dp))
        } else {
            val placeholder = if (p.mediaType == ProofMediaType.VIDEO) stringResource(R.string.proof_media_type_video) else stringResource(R.string.proof_media_type_image)
            RemoteImage(p.thumbnailUrl, Modifier.size(56.dp).clip(RoundedCornerShape(12.dp)).background(DQColors.White), placeholder = placeholder)
        }
        Column(Modifier.weight(1f)) {
            Txt(p.missionContent, size = 14f, weight = Bold, maxLines = 1)
            val date = p.createdAtMs?.let { localizedKstDateTime(it) }
            Txt(
                if (date == null) stringResource(R.string.pending_proof_author_fmt, p.user.nickname)
                else stringResource(R.string.pending_proof_author_with_time_fmt, p.user.nickname, date),
                size = 11.5f,
                color = DQColors.Muted,
            )
        }
        Txt(stringResource(R.string.pending_proof_view_action), size = 12f, weight = Bold, color = DQColors.PrimaryStrong)
    }
}
