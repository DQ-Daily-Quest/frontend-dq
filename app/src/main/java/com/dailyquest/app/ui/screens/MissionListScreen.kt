package com.dailyquest.app.ui.screens

import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyRow
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.rememberScrollState
import androidx.compose.foundation.verticalScroll
import androidx.compose.runtime.Composable
import androidx.compose.runtime.getValue
import androidx.compose.runtime.mutableStateOf
import androidx.compose.runtime.saveable.rememberSaveable
import androidx.compose.runtime.setValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.MissionState
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.Routes
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.Chip
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.LanguageCoinActions
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Tab
import com.dailyquest.app.ui.components.TabBar
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.mission.LocalMyMissions
import com.dailyquest.app.ui.mission.MissionFilter
import com.dailyquest.app.ui.mission.RoomMission
import com.dailyquest.app.ui.theme.DQColors

/**
 * 하단 미션 탭 — 서버의 내 미션(GET /missions/mine)을 방별 라벨과 함께 상태로 나눠 보여준다.
 * 서버는 진행 중인 미션만 내려주므로 마감된 미션은 각 방의 미션 탭(마감 필터)에서 확인한다.
 */
@Composable
fun MissionListScreen() {
    val nav = LocalNav.current
    val vm = LocalMyMissions.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val now = rememberNowMs(ui.groups)
    var filterName by rememberSaveable { mutableStateOf(MissionFilter.ALL.name) }
    val filter = MissionFilter.valueOf(filterName)

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("missionList")) {
            NavHeader(stringResource(R.string.tab_mission), divider = true, right = { LanguageCoinActions(coinTag = "missionCoin") })
            if (ui.loaded && ui.groups.isNotEmpty()) LazyRow(
                Modifier.fillMaxWidth().testTag("missionFilters"),
                contentPadding = androidx.compose.foundation.layout.PaddingValues(horizontal = 16.dp, vertical = 10.dp),
                horizontalArrangement = Arrangement.spacedBy(8.dp),
            ) {
                items(MissionFilter.values().toList()) { f ->
                    Chip(
                        stringResource(R.string.mission_filter_chip_fmt, missionFilterLabel(f), ui.count(f, now)),
                        f == filter,
                        Modifier.testTag("missionFilter-${f.name}"),
                    ) { filterName = f.name }
                }
            }
            Column(
                Modifier.weight(1f).verticalScroll(rememberScrollState()).padding(horizontal = 16.dp, vertical = 12.dp),
            ) {
                Txt(
                    stringResource(R.string.mission_today_fmt, missionKstDateLabel(System.currentTimeMillis())),
                    size = 12f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp, bottom = 8.dp),
                )
                when {
                    ui.initialLoading || (!ui.loaded && ui.error == null) ->
                        MissionEmptyNote(stringResource(R.string.mission_loading))
                    ui.error != null -> Row(verticalAlignment = Alignment.CenterVertically, horizontalArrangement = Arrangement.spacedBy(8.dp)) {
                        Txt(ui.error.orEmpty(), size = 12f, color = DQColors.Orange, modifier = Modifier.weight(1f).testTag("missionListError"))
                        Btn(stringResource(R.string.common_retry), Modifier.width(88.dp).height(34.dp), style = BtnStyle.Outline, size = 12f) {
                            if (ui.loaded) vm.refresh() else vm.retry()
                        }
                    }
                }
                if (ui.loaded) {
                    when {
                        ui.groups.isEmpty() -> MissionEmptyNote(stringResource(R.string.mission_no_rooms), Modifier.testTag("missionListNoRooms"))
                        ui.isEmpty -> MissionEmptyNote(stringResource(R.string.mission_empty_active), Modifier.testTag("missionListEmpty"))
                        filter != MissionFilter.ALL -> {
                            val items = ui.filtered(filter, now)
                            if (items.isEmpty()) MissionEmptyNote(emptyMessage(filter), Modifier.testTag("missionFilterEmpty"))
                            else MissionSection(missionFilterLabel(filter), items, ui.userId, now) { rm ->
                                nav.navigate(Routes.missionDetail(rm.mission.missionId, rm.roomId))
                            }
                        }
                        else -> {
                            val order = listOf(
                                MissionState.RESUBMIT_NEEDED to stringResource(R.string.mission_section_resubmit_needed),
                                MissionState.DOABLE to stringResource(R.string.mission_section_doable),
                                MissionState.PENDING_REVIEW to stringResource(R.string.mission_section_pending),
                                MissionState.DONE to stringResource(R.string.mission_section_done),
                                MissionState.NOT_APPLICABLE to stringResource(R.string.mission_section_sent),
                                MissionState.PROOF_OTHER to stringResource(R.string.mission_section_proof_submitted),
                            )
                            order.forEach { (state, title) ->
                                val items = ui.byState(state, now)
                                if (items.isNotEmpty()) MissionSection(title, items, ui.userId, now) { rm ->
                                    nav.navigate(Routes.missionDetail(rm.mission.missionId, rm.roomId))
                                }
                            }
                            Txt(
                                stringResource(R.string.mission_closed_hint),
                                size = 11f, color = DQColors.Muted, modifier = Modifier.padding(start = 4.dp, top = 16.dp),
                            )
                        }
                    }
                }
            }
            TabBar(Tab.Mission)
        }
    }
}

@Composable
private fun missionFilterLabel(filter: MissionFilter): String = when (filter) {
    MissionFilter.ALL -> stringResource(R.string.mission_filter_all)
    MissionFilter.TODO -> stringResource(R.string.mission_filter_todo)
    MissionFilter.PENDING -> stringResource(R.string.mission_filter_pending)
    MissionFilter.DONE -> stringResource(R.string.mission_filter_done)
    MissionFilter.REJECTED -> stringResource(R.string.mission_filter_rejected)
    MissionFilter.SENT -> stringResource(R.string.mission_filter_sent)
}

@Composable
private fun MissionSection(
    title: String,
    items: List<RoomMission>,
    userId: Long?,
    now: Long,
    onClick: (RoomMission) -> Unit,
) {
    Row(Modifier.fillMaxWidth().padding(top = 14.dp, bottom = 8.dp, start = 4.dp), verticalAlignment = Alignment.CenterVertically) {
        Txt(title, size = 15f, weight = Bold)
        Txt("  ${items.size}", size = 12f, color = DQColors.Muted)
    }
    Column(verticalArrangement = Arrangement.spacedBy(8.dp)) {
        items.forEach { rm -> MissionCard(rm.mission, rm.roomName, userId, now) { onClick(rm) } }
    }
}

@Composable
private fun emptyMessage(f: MissionFilter): String = when (f) {
    MissionFilter.ALL -> stringResource(R.string.mission_empty_active)
    MissionFilter.TODO -> stringResource(R.string.mission_filter_empty_todo)
    MissionFilter.PENDING -> stringResource(R.string.mission_filter_empty_pending)
    MissionFilter.DONE -> stringResource(R.string.mission_filter_empty_done)
    MissionFilter.REJECTED -> stringResource(R.string.mission_filter_empty_rejected)
    MissionFilter.SENT -> stringResource(R.string.mission_filter_empty_sent)
}
