package com.dailyquest.app.ui.safety

import androidx.compose.foundation.background
import androidx.compose.foundation.border
import androidx.compose.foundation.layout.Arrangement
import androidx.compose.foundation.layout.Box
import androidx.compose.foundation.layout.Column
import androidx.compose.foundation.layout.PaddingValues
import androidx.compose.foundation.layout.Row
import androidx.compose.foundation.layout.fillMaxSize
import androidx.compose.foundation.layout.fillMaxWidth
import androidx.compose.foundation.layout.height
import androidx.compose.foundation.layout.padding
import androidx.compose.foundation.layout.width
import androidx.compose.foundation.lazy.LazyColumn
import androidx.compose.foundation.lazy.items
import androidx.compose.foundation.shape.RoundedCornerShape
import androidx.compose.material3.CircularProgressIndicator
import androidx.compose.runtime.Composable
import androidx.compose.runtime.LaunchedEffect
import androidx.compose.runtime.getValue
import androidx.compose.ui.Alignment
import androidx.compose.ui.Modifier
import androidx.compose.ui.draw.clip
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.style.TextAlign
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import androidx.lifecycle.viewmodel.compose.viewModel
import com.dailyquest.app.R
import com.dailyquest.app.data.mission.MissionTime
import com.dailyquest.app.data.safety.BlockedUser
import com.dailyquest.app.navigation.LocalNav
import com.dailyquest.app.navigation.backOrHome
import com.dailyquest.app.ui.avatar.ProfileFace
import com.dailyquest.app.ui.components.Bold
import com.dailyquest.app.ui.components.Btn
import com.dailyquest.app.ui.components.BtnStyle
import com.dailyquest.app.ui.components.DqScreen
import com.dailyquest.app.ui.components.LocalDqToast
import com.dailyquest.app.ui.components.NavHeader
import com.dailyquest.app.ui.components.Txt
import com.dailyquest.app.ui.room.LocalAppContainer
import com.dailyquest.app.ui.screens.missionKstDateLabel
import com.dailyquest.app.ui.theme.DQColors

/**
 * 마이 → "차단 관리" (사용자 신고·차단 S-4, api.md 13.3). 차단한 사람(최근 순)과 "차단 풀기".
 * 화면에 들어올 때마다 새로 받는다(다른 화면에서 차단했을 수 있다).
 */
@Composable
fun BlockedUsersScreen(vm: BlockedUsersViewModel = viewModel(factory = BlockedUsersViewModel.Factory(LocalAppContainer.current))) {
    val nav = LocalNav.current
    val ui by vm.ui.collectAsStateWithLifecycle()
    val toast = LocalDqToast.current
    LaunchedEffect(Unit) { vm.load() }
    LaunchedEffect(ui.message) { ui.message?.let { toast.show(it, isError = ui.messageIsError); vm.consumeMessage() } }

    DqScreen {
        Column(Modifier.fillMaxSize().testTag("blockedUsers")) {
            NavHeader(stringResource(R.string.my_blocked_users), divider = true, onBack = { nav.backOrHome() })
            // 차단하면 바뀌는 것(api.md 13.2). 상대에게는 알리지 않는다.
            Txt(
                stringResource(R.string.blocked_users_description),
                size = 12.5f, color = DQColors.Muted, modifier = Modifier.padding(start = 20.dp, end = 20.dp, top = 14.dp),
            )
            when {
                !ui.loaded && ui.error == null -> Box(Modifier.fillMaxSize(), contentAlignment = Alignment.Center) { CircularProgressIndicator() }
                ui.error != null && !ui.loaded -> Column(
                    Modifier.fillMaxSize().padding(24.dp).testTag("blockedUsersError"),
                    horizontalAlignment = Alignment.CenterHorizontally, verticalArrangement = Arrangement.Center,
                ) {
                    Txt(ui.error.orEmpty(), size = 14f, color = DQColors.Muted, align = TextAlign.Center)
                    Btn(stringResource(R.string.common_retry), Modifier.padding(top = 14.dp).width(140.dp).height(44.dp), enabled = !ui.loading) { vm.load() }
                }
                ui.items.isEmpty() -> Box(Modifier.fillMaxSize().testTag("blockedUsersEmpty"), contentAlignment = Alignment.Center) {
                    Txt(stringResource(R.string.blocked_users_empty), size = 14f, color = DQColors.Muted)
                }
                else -> LazyColumn(Modifier.fillMaxSize(), contentPadding = PaddingValues(16.dp), verticalArrangement = Arrangement.spacedBy(10.dp)) {
                    items(ui.items, key = { it.userId }) { u -> BlockedRow(u, busy = u.userId in ui.unblocking) { vm.unblock(u) } }
                }
            }
        }
    }
}

@Composable
private fun BlockedRow(u: BlockedUser, busy: Boolean, onUnblock: () -> Unit) {
    val shape = RoundedCornerShape(16.dp)
    Row(
        Modifier.fillMaxWidth().clip(shape).background(DQColors.White).border(1.dp, DQColors.Line, shape)
            .padding(horizontal = 14.dp, vertical = 12.dp).testTag("blocked-${u.userId}"),
        verticalAlignment = Alignment.CenterVertically,
        horizontalArrangement = Arrangement.spacedBy(12.dp),
    ) {
        ProfileFace(u.avatar, 44.dp, contentDescription = stringResource(R.string.room_manage_member_avatar_desc_fmt, u.nickname))
        Column(Modifier.weight(1f)) {
            Txt(u.nickname, size = 15f, weight = Bold, maxLines = 1)
            MissionTime.parse(u.blockedAt)?.let { Txt(stringResource(R.string.blocked_users_date_fmt, missionKstDateLabel(it)), size = 12f, color = DQColors.Muted, modifier = Modifier.padding(top = 2.dp)) }
        }
        Btn(
            if (busy) stringResource(R.string.blocked_users_unblocking) else stringResource(R.string.blocked_users_unblock), Modifier.height(38.dp).testTag("unblock-${u.userId}"),
            style = BtnStyle.Outline, size = 13f, enabled = !busy, onClick = onUnblock,
        )
    }
}
