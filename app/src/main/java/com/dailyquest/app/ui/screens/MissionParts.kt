package com.dailyquest.app.ui.screens

import androidx.compose.foundation.background
import androidx.compose.foundation.clickable
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.runtime.Composable
import androidx.compose.runtime.remember
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.platform.LocalContext
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.Mission
import com.dailyquest.app.data.mission.MissionTime
import com.dailyquest.app.data.mission.MissionState
import com.dailyquest.app.data.mission.MissionType
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.DqCard
import com.dailyquest.app.ui.components.DqIcon
import com.dailyquest.app.ui.components.Medium
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.i18n.localizedLabel
import com.dailyquest.app.ui.theme.DQColors
import java.text.SimpleDateFormat
import java.util.Date
import java.util.Locale
import java.util.TimeZone

/** 화면 구성 시점의 현재 시각. 마감 계산에만 쓰며 composition 동안 고정한다. */
@Composable
fun rememberNowMs(key: Any? = null): Long = remember(key) { System.currentTimeMillis() }

private val KST: TimeZone = TimeZone.getTimeZone("Asia/Seoul")

@Composable
private fun currentLocale(): Locale {
    val config = LocalContext.current.resources.configuration
    return config.locales.get(0) ?: Locale.getDefault()
}

private fun formatKst(epochMs: Long, locale: Locale, pattern: String): String {
    return SimpleDateFormat(pattern, locale).apply { timeZone = KST }.format(Date(epochMs))
}

@Composable
fun missionKstDateLabel(epochMs: Long): String =
    formatKst(epochMs, currentLocale(), stringResource(R.string.mission_kst_date_pattern))

@Composable
fun MissionState.label(): String = when (this) {
    MissionState.DOABLE -> stringResource(R.string.mission_state_doable)
    MissionState.RESUBMIT_NEEDED -> stringResource(R.string.mission_state_resubmit_needed)
    MissionState.PENDING_REVIEW -> stringResource(R.string.mission_state_pending_review)
    MissionState.DONE -> stringResource(R.string.mission_state_done)
    MissionState.EXPIRED -> stringResource(R.string.mission_state_expired)
    MissionState.NOT_APPLICABLE -> stringResource(R.string.mission_state_not_applicable)
    MissionState.PROOF_OTHER -> stringResource(R.string.mission_state_proof_other)
}

/** "{닉네임}님이 보낸 미션" / "오늘의 미션" / "내가 보낸 미션" */
@Composable
fun Mission.originLabel(myUserId: Long?): String = when {
    type == MissionType.APP -> stringResource(R.string.mission_origin_today)
    isCreatedBy(myUserId) -> stringResource(R.string.mission_origin_mine)
    else -> stringResource(
        R.string.mission_origin_from_member_fmt,
        createdBy?.nickname ?: stringResource(R.string.mission_member_fallback),
    )
}

@Composable
fun Mission.targetLabel(): String = when {
    type == MissionType.APP -> stringResource(R.string.mission_target_all_members)
    assignee != null -> stringResource(R.string.mission_target_assignee_fmt, assignee.nickname)
    else -> stringResource(R.string.mission_target_all_members)
}

@Composable
private fun remainingLabel(dueMs: Long, nowMs: Long): String {
    return MissionTime.remaining(dueMs, nowMs).localizedLabel()
}

@Composable
fun Mission.dueLabel(nowMs: Long): String {
    val due = dueAtMs ?: return stringResource(R.string.mission_due_unknown)
    val dueDate = formatKst(due, currentLocale(), stringResource(R.string.mission_kst_datetime_pattern))
    return stringResource(R.string.mission_due_line_fmt, dueDate, remainingLabel(due, nowMs))
}

/** 방 이름·유형·내용·보상·마감·상태를 보여주는 미션 카드. 여러 방의 미션을 구분하기 위해 방 이름을 항상 표시한다. */
@Composable
fun MissionCard(
    mission: Mission,
    roomName: String?,
    myUserId: Long?,
    nowMs: Long,
    modifier: Modifier = Modifier,
    onClick: () -> Unit,
) {
    val state = mission.state(myUserId, nowMs)
    DqCard(
        modifier.fillMaxWidth().testTag("mission-${mission.missionId}"),
        radius = 16.dp, soft = true,
    ) {
        // 글자 너비만이 아니라 카드 전체가 눌린다.
        Column(Modifier.fillMaxWidth().clickable(onClick = onClick).padding(horizontal = 14.dp, vertical = 12.dp)) {
            Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(6.dp)) {
                if (roomName != null) {
                    Box(Modifier.background(DQColors.Soft, RoundedCornerShape(10.dp)).padding(horizontal = 8.dp, vertical = 2.dp)) {
                        Txt(roomName, size = 10.5f, weight = Bold, color = DQColors.Green, maxLines = 1)
                    }
                }
                Txt(mission.originLabel(myUserId), size = 10.5f, color = DQColors.Muted, maxLines = 1)
            }
            Txt(mission.content, size = 15f, weight = Bold, modifier = Modifier.padding(top = 6.dp))
            Row(
                Modifier.padding(top = 8.dp), verticalAlignment = Alignment.CenterVertically,
                horizontalArrangement = Arrangement.spacedBy(4.dp),
            ) {
                DqIcon(R.drawable.ic_coin_sm, 18.dp)
                Txt(stringResource(R.string.mission_reward_fmt, mission.rewardCoins), size = 12f, weight = Bold)
                Txt(stringResource(R.string.mission_state_with_dot_fmt, state.label()), size = 11.5f, weight = Medium, color = DQColors.Muted)
            }
            Txt(mission.dueLabel(nowMs), size = 11f, color = DQColors.Muted, modifier = Modifier.padding(top = 4.dp))
        }
    }
}

@Composable
fun MissionEmptyNote(text: String, modifier: Modifier = Modifier) {
    Txt(text, size = 12.5f, color = DQColors.Muted, modifier = modifier.fillMaxWidth().padding(vertical = 14.dp, horizontal = 4.dp))
}
