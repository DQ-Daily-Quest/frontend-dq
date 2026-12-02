package com.dailyquest.app.ui.screens

import androidx.compose.foundation.layout.*
import androidx.compose.runtime.*
import androidx.compose.ui.Modifier
import androidx.compose.ui.platform.testTag
import androidx.compose.ui.res.stringResource
import androidx.compose.ui.text.input.KeyboardType
import androidx.compose.ui.unit.dp
import androidx.lifecycle.compose.collectAsStateWithLifecycle
import com.dailyquest.app.R
import com.dailyquest.app.navigation.*
import com.dailyquest.app.ui.components.*
import com.dailyquest.app.ui.room.CreateRoomViewModel
import com.dailyquest.app.ui.theme.DQColors

/** 방 만들기 — 서버(POST /rooms)에 생성한다. 초기 공개 여부는 진입한 탭이 정하고 화면에서 바꿀 수 있다. */
@Composable
fun CreateRoomScreen(viewModel: CreateRoomViewModel) {
    val nav = LocalNav.current
    val ui by viewModel.ui.collectAsStateWithLifecycle()

    // 성공 이벤트는 한 번만 처리한다. 이동 후 비우고, 생성 화면은 back stack에서 제거해 뒤로가기로 재생성되지 않는다.
    LaunchedEffect(ui.created) {
        val created = ui.created ?: return@LaunchedEffect
        viewModel.consumeCreated()
        nav.navigate(Routes.room(created.roomId)) {
            popUpTo(Routes.CREATE_ROOM_ROUTE) { inclusive = true }
            launchSingleTop = true
        }
    }

    DqScreen {
        Column(Modifier.testTag("realCreateRoom")) {
            NavHeader(stringResource(R.string.create_room_title))
            FormBody {
                FieldLabel(stringResource(R.string.create_room_field_name), first = true)
                DqTextField(ui.name, viewModel::onNameChange, stringResource(R.string.create_room_hint_name), maxLength = 20)
                FieldError(ui.nameError)
                FieldLabel(stringResource(R.string.create_room_field_description_optional))
                DqTextArea(ui.description, viewModel::onDescriptionChange, stringResource(R.string.create_room_hint_description), height = 110.dp)
                FieldError(ui.descriptionError)
                FieldLabel(stringResource(R.string.create_room_field_visibility))
                Row(horizontalArrangement = Arrangement.spacedBy(10.dp)) {
                    Chip(stringResource(R.string.create_room_visibility_private), !ui.isPublic) { viewModel.onPublicChange(false) }
                    Chip(stringResource(R.string.create_room_visibility_public), ui.isPublic) { viewModel.onPublicChange(true) }
                }
                InfoNote(if (ui.isPublic) stringResource(R.string.create_room_visibility_note_public) else stringResource(R.string.create_room_visibility_note_private))
                FieldLabel(stringResource(R.string.create_room_field_capacity))
                DqTextField(ui.maxMembers, viewModel::onMaxMembersChange, stringResource(R.string.create_room_hint_max_members), keyboardType = KeyboardType.Number, maxLength = 3)
                FieldError(ui.maxMembersError)
                FieldError(ui.serverError)
                if (ui.outcomeUnknown) {
                    Txt(
                        stringResource(R.string.create_room_outcome_unknown), size = 12.5f, color = DQColors.Orange,
                        modifier = Modifier.padding(top = 16.dp).testTag("createOutcomeUnknown"),
                    )
                }
            }
        }
        BottomCta {
            Btn(
                if (ui.submitting) stringResource(R.string.create_room_submitting) else stringResource(R.string.create_room_title),
                Modifier.fillMaxWidth().height(50.dp),
                enabled = !ui.submitting,
            ) { viewModel.submit() }
        }
    }
}

@Composable
private fun FieldError(message: String?) {
    if (message != null) Txt(message, size = 12f, color = DQColors.Orange, modifier = Modifier.padding(start = 4.dp, top = 6.dp))
}
