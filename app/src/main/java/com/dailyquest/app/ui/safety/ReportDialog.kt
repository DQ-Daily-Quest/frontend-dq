package com.dailyquest.app.ui.safety

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.Spacer
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.size
import androidx.compose.foundation.selection.selectable
import androidx.compose.foundation.shape.CircleShape
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.semantics.Role
import androidx.compose.ui.text.font.FontWeight
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.data.safety.REPORT_DETAIL_MAX
import com.dailyquest.app.data.safety.ReportReason
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.DqDialogButton
import com.dailyquest.app.ui.components.DqIconBadge
import com.dailyquest.app.ui.components.DqPopup
import com.dailyquest.app.ui.components.DqTextField
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.theme.DQColors

/**
 * 신고 창 (사용자 신고·차단, api.md 13.1). 사람·인증·방 신고가 함께 쓴다.
 * 사유 8개 중 하나를 골라야 "신고하기"를 누를 수 있고, 설명은 선택([REPORT_DETAIL_MAX]자까지).
 */
@Composable
fun ReportDialog(
    title: String,
    reason: ReportReason?,
    detail: String,
    sending: Boolean,
    onChoose: (ReportReason) -> Unit,
    onDetail: (String) -> Unit,
    onConfirm: () -> Unit,
    onDismiss: () -> Unit,
) {
    DqPopup(onDismiss, tag = "reportDialog") {
        Column(Modifier.fillMaxWidth(), horizontalAlignment = Alignment.CenterHorizontally) {
            DqIconBadge(R.drawable.ic_alert, DQColors.Report)
            Txt(title, size = 19f, weight = Bold, color = DQColors.InkGreen, align = TextAlign.Center, modifier = Modifier.padding(top = 14.dp))
            Txt(stringResource(R.string.safety_report_reason_prompt), size = 14f, color = DQColors.Ink, modifier = Modifier.padding(top = 6.dp))
            // 두 줄씩: 8개를 한 화면에 담는다.
            Column(Modifier.padding(top = 14.dp).fillMaxWidth(), verticalArrangement = Arrangement.spacedBy(8.dp)) {
                ReportReason.entries.chunked(2).forEach { pair ->
                    Row(Modifier.fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        pair.forEach { r -> ReasonCell(r, selected = r == reason, Modifier.weight(1f)) { onChoose(r) } }
                        if (pair.size == 1) Spacer(Modifier.weight(1f))
                    }
                }
            }
            DqTextField(
                detail, onDetail, placeholder = stringResource(R.string.safety_report_detail_optional),
                modifier = Modifier.padding(top = 12.dp).fillMaxWidth().testTag("reportDetail"),
                maxLength = REPORT_DETAIL_MAX,
            )
            Row(Modifier.padding(top = 18.dp).fillMaxWidth(), horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                DqDialogButton(stringResource(R.string.common_cancel), Modifier.weight(1f).testTag("reportCancel"), filled = false, onClick = onDismiss)
                DqDialogButton(
                    stringResource(R.string.safety_report_action), Modifier.weight(1f).testTag("reportConfirm"),
                    color = DQColors.Report, enabled = reason != null && !sending, onClick = onConfirm,
                )
            }
        }
    }
}

@Composable
private fun ReasonCell(reason: ReportReason, selected: Boolean, modifier: Modifier, onClick: () -> Unit) {
    val shape = RoundedCornerShape(12.dp)
    Row(
        modifier.clip(shape)
            .background(if (selected) DQColors.Soft else DQColors.White)
            .border(if (selected) 2.dp else 1.dp, if (selected) DQColors.InkGreen else DQColors.Line, shape)
            .selectable(selected = selected, role = Role.RadioButton, onClick = onClick)
            .padding(horizontal = 10.dp, vertical = 11.dp)
            .testTag("reportReason_${reason.name}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(8.dp),
    ) {
        Box(
            Modifier.size(16.dp).clip(CircleShape).border(2.dp, if (selected) DQColors.InkGreen else DQColors.Line, CircleShape),
            contentAlignment = Alignment.Center,
        ) {
            if (selected) Box(Modifier.size(8.dp).clip(CircleShape).background(DQColors.InkGreen))
        }
        Txt(stringResource(reason.labelRes), size = 13.5f, weight = if (selected) Bold else FontWeight.Normal, color = DQColors.Ink, maxLines = 1)
    }
}
