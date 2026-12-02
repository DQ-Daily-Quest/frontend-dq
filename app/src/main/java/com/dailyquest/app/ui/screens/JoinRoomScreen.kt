package com.dailyquest.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.navigation.*
import com.dailyquest.app.ui.components.*
import com.dailyquest.app.ui.room.ALREADY_JOINED_CODE_MESSAGE
import com.dailyquest.app.ui.room.JOIN_UNKNOWN_MESSAGE
import com.dailyquest.app.ui.room.RoomJoinViewModel
import com.dailyquest.app.ui.theme.DQColors

/** 초대코드 참여 — 서버(POST /rooms/join)로 참여한다. */
@Composable
fun JoinRoomScreen(viewModel: RoomJoinViewModel) {
    val nav = LocalNav.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    // 성공 이벤트는 한 번만 처리하고 참여 화면은 back stack에서 제거한다.
    LaunchedEffect(ui.joinedRoomId) {
        val roomId = ui.joinedRoomId ?: return@LaunchedEffect
        viewModel.consumeJoined()
        nav.navigate(Routes.room(roomId)) {
            popUpTo(Routes.JOIN_ROOM) { inclusive = true }
            launchSingleTop = true
        }
    }

    DqScreen {
        Column(Modifier.testTag("realJoinRoom")) {
            NavHeader(stringResource(R.string.join_room_title))
            FormBody {
                FieldLabel(stringResource(R.string.join_room_field_code), first = true)
                DqTextField(ui.code, viewModel::onCodeChange, stringResource(R.string.join_room_hint_code), maxLength = 30)
                InfoNote(stringResource(R.string.join_room_info))
                (ui.codeError ?: ui.error)?.let {
                    Txt(localizeJoinMessage(it), color = DQColors.Orange, modifier = Modifier.padding(top = 16.dp))
                }
                if (ui.outcomeUnknown) {
                    Txt(stringResource(R.string.join_room_outcome_unknown), size = 12.5f, color = DQColors.Orange,
                        modifier = Modifier.padding(top = 16.dp).testTag("joinOutcomeUnknown"))
                }
            }
        }
        BottomCta {
            Btn(
                if (ui.submitting) stringResource(R.string.join_room_submitting) else stringResource(R.string.join_room_action),
                Modifier.fillMaxWidth().height(50.dp),
                enabled = !ui.submitting,
            ) { viewModel.joinByCode() }
        }
    }
}

@Composable
private fun localizeJoinMessage(message: String): String = when (message) {
    JOIN_UNKNOWN_MESSAGE -> stringResource(R.string.join_room_outcome_unknown)
    ALREADY_JOINED_CODE_MESSAGE -> stringResource(R.string.join_room_already_joined)
    else -> message
}
